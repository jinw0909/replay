package com.replay.domain.connection.service;

import com.replay.domain.connection.dto.*;
import com.replay.domain.connection.entity.*;
import com.replay.domain.connection.repository.ConnectionInvitationRepository;
import com.replay.domain.connection.repository.UserConnectionRepository;
import com.replay.domain.lesson.entity.Lesson;
import com.replay.domain.lesson.entity.LessonStatus;
import com.replay.domain.lesson.repository.LessonRepository;
import com.replay.domain.lesson.service.LessonService;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConnectionInvitationService {

    private static final Duration EXPIRATION =
            Duration.ofDays(7);

    private static final int MAX_ACTIVE_INVITATIONS = 10;

    private final UserRepository userRepository;

    private final LessonRepository lessonRepository;

    private final LessonService lessonService;

    private final UserConnectionRepository
            userConnectionRepository;

    private final ConnectionInvitationRepository
            connectionInvitationRepository;

    private final InvitationCodeGenerator
            invitationCodeGenerator;

    @Transactional
    public InvitationCreateResponse createInvitation(
            String username,
            InvitationCreateRequest request
    ) {

        User inviter = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        InvitationType type = request.type();

        validateInvitation(inviter, type);

        Instant now = Instant.now();

        long activeCount = connectionInvitationRepository
                .countByInviter_IdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(
                        inviter.getId(),
                        now
                );

        if (activeCount >= MAX_ACTIVE_INVITATIONS) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.invitationLimit"
            );
        }

        String code = invitationCodeGenerator.generate();

        String codeHash = invitationCodeGenerator.hash(code);

        ConnectionInvitation invitation =
                new ConnectionInvitation(
                        inviter,
                        type,
                        codeHash,
                        now,
                        now.plus(EXPIRATION)
                );

        connectionInvitationRepository.save(invitation);

        return new InvitationCreateResponse(
                invitation.getId(),
                invitation.getType(),
                code,
                invitation.getCreatedAt(),
                invitation.getExpiresAt()
        );
    }

    private void validateInvitation(
            User inviter,
            InvitationType type
    ) {

        if (type == InvitationType.INVITE_COACH
                && hasActiveLesson(inviter.getId())) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.lesson.alreadyActive"
            );
        }
    }

    public InvitationPreviewResponse previewInvitation(
            String username,
            InvitationCodeRequest request
    ) {

        User recipient = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        String codeHash = invitationCodeGenerator.hash(
                request.code()
        );

        ConnectionInvitation invitation =
                connectionInvitationRepository
                        .findByCodeHash(codeHash)
                        .orElseThrow(this::invalidInvitation);

        validateAvailability(invitation);

        ConnectionParties parties = resolveParties(
                invitation,
                recipient
        );

        validateConnection(parties);

        User inviter = invitation.getInviter();

        return new InvitationPreviewResponse(
                invitation.getId(),
                invitation.getType(),
                inviter.getId(),
                inviter.getUsername(),
                inviter.getNickname(),
                invitation.getExpiresAt()
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InvitationAcceptResponse acceptInvitation(
            String username,
            InvitationCodeRequest request
    ) {

        String codeHash = invitationCodeGenerator.hash(
                request.code()
        );

        Long recipientId = userRepository
                .findIdByUsername(username)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        Long inviterId = connectionInvitationRepository
                .findInviterIdByCodeHash(codeHash)
                .orElseThrow(this::invalidInvitation);

        if (recipientId.equals(inviterId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.selfConnection"
            );
        }

        // ID 순서대로 잠금을 획득한다.
        User first = lockUser(
                Math.min(recipientId, inviterId)
        );

        User second = lockUser(
                Math.max(recipientId, inviterId)
        );

        User recipient = first.getId().equals(recipientId)
                ? first
                : second;

        ConnectionInvitation invitation =
                connectionInvitationRepository
                        .findByCodeHashForUpdate(codeHash)
                        .orElseThrow(this::invalidInvitation);

        validateAvailability(invitation);

        ConnectionParties parties = resolveParties(
                invitation,
                recipient
        );

        validateConnection(parties);

        if (parties.isLesson()) {

            Lesson lesson = lessonService.createLesson(
                    parties.student().getId(),
                    parties.connectedUser().getId()
            );

            invitation.use(recipient, Instant.now());

            return new InvitationAcceptResponse(
                    null,
                    lesson.getId(),
                    invitation.getType(),
                    lesson.getStudent().getId(),
                    lesson.getCoach().getId(),
                    lesson.getStartedAt()
            );
        }

        UserConnection connection =
                userConnectionRepository
                        .findByStudent_IdAndConnectedUser_Id(
                                parties.student().getId(),
                                parties.connectedUser().getId()
                        )
                        .orElse(null);

        if (connection == null) {

            connection = new UserConnection(
                    parties.student(),
                    parties.connectedUser(),
                    ConnectionType.OBSERVER
            );

        } else {

            connection.reconnect(ConnectionType.OBSERVER);

        }

        connection = userConnectionRepository.save(connection);

        invitation.use(recipient, Instant.now());

        return new InvitationAcceptResponse(
                connection.getId(),
                null,
                invitation.getType(),
                connection.getStudent().getId(),
                connection.getConnectedUser().getId(),
                connection.getConnectedAt()
        );
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));
    }

    private ApiException invalidInvitation() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.connection.invalidInvitation"
        );
    }

    private void validateAvailability(
            ConnectionInvitation invitation
    ) {

        if (!invitation.isAvailable(Instant.now())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.invitationUnavailable"
            );
        }
    }

    private ConnectionParties resolveParties(
            ConnectionInvitation invitation,
            User recipient
    ) {

        User inviter = invitation.getInviter();

        if (!inviter.isEnabled() || !recipient.isEnabled()) {
            throw invalidInvitation();
        }

        if (inviter.getId().equals(recipient.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.selfConnection"
            );
        }

        ConnectionParties parties = switch (invitation.getType()) {

            case INVITE_COACH -> new ConnectionParties(
                    inviter,
                    recipient,
                    InvitationType.INVITE_COACH
            );

            case INVITE_STUDENT -> new ConnectionParties(
                    recipient,
                    inviter,
                    InvitationType.INVITE_STUDENT
            );

            case INVITE_OBSERVER -> new ConnectionParties(
                    inviter,
                    recipient,
                    InvitationType.INVITE_OBSERVER
            );
        };

        return parties;
    }

    private void validateConnection(
            ConnectionParties parties
    ) {

        if (parties.isLesson()) {

            if (hasActiveLesson(parties.student().getId())) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.lesson.alreadyActive"
                );
            }

            return;
        }

        boolean alreadyConnected = userConnectionRepository
                .findByStudent_IdAndConnectedUser_Id(
                        parties.student().getId(),
                        parties.connectedUser().getId()
                )
                .map(UserConnection::isActive)
                .orElse(false);

        if (alreadyConnected) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.alreadyConnected"
            );
        }
    }

    private boolean hasActiveLesson(Long studentId) {

        return lessonRepository.existsByStudent_IdAndStatus(
                studentId,
                LessonStatus.ACTIVE
        );
    }

    private record ConnectionParties(
            User student,
            User connectedUser,
            InvitationType type
    ) {

        boolean isLesson() {
            return type == InvitationType.INVITE_COACH
                    || type == InvitationType.INVITE_STUDENT;
        }
    }

    public List<InvitationSummaryResponse> getInvitations(
            String username
    ) {

        User inviter = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        Instant now = Instant.now();

        return connectionInvitationRepository
                .findAllByInviter_IdOrderByCreatedAtDesc(
                        inviter.getId()
                )
                .stream()
                .map(invitation ->
                        toSummaryResponse(invitation, now)
                )
                .toList();
    }

    @Transactional
    public void revokeInvitation(
            String username,
            Long invitationId
    ) {

        User inviter = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        ConnectionInvitation invitation =
                connectionInvitationRepository
                        .findByIdAndInviterIdForUpdate(
                                invitationId,
                                inviter.getId()
                        )
                        .orElseThrow(this::invalidInvitation);

        Instant now = Instant.now();

        if (!invitation.isAvailable(now)) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.invitationUnavailable"
            );
        }

        invitation.revoke(now);
    }

    private InvitationSummaryResponse toSummaryResponse(
            ConnectionInvitation invitation,
            Instant now
    ) {

        User usedBy = invitation.getUsedBy();

        return new InvitationSummaryResponse(
                invitation.getId(),
                invitation.getType(),
                invitation.getStatus(now),
                invitation.getCreatedAt(),
                invitation.getExpiresAt(),

                usedBy != null
                        ? usedBy.getId()
                        : null,

                usedBy != null
                        ? usedBy.getUsername()
                        : null,

                usedBy != null
                        ? usedBy.getNickname()
                        : null,

                invitation.getUsedAt(),
                invitation.getRevokedAt()
        );
    }
}