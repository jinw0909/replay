package com.replay.domain.lesson.service;

import com.replay.domain.lesson.dto.*;
import com.replay.domain.lesson.entity.*;
import com.replay.domain.lesson.repository.LessonInvitationRepository;
import com.replay.domain.lesson.entity.Lesson;
import com.replay.domain.lesson.entity.LessonStatus;
import com.replay.domain.lesson.repository.LessonRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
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
public class LessonInvitationService {

    private static final Duration EXPIRATION =
            Duration.ofDays(7);

    private static final int MAX_ACTIVE_INVITATIONS = 10;

    private final PlayerRepository playerRepository;

    private final LessonRepository lessonRepository;

    private final LessonService lessonService;

    private final LessonInvitationRepository
            lessonInvitationRepository;

    private final InvitationCodeGenerator
            invitationCodeGenerator;

    @Transactional
    public InvitationCreateResponse createInvitation(
            String username,
            InvitationCreateRequest request
    ) {

        Player inviter = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        InvitationType type = request.type();

        validateInvitation(inviter, type);

        Instant now = Instant.now();

        long activeCount = lessonInvitationRepository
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

        LessonInvitation invitation =
                new LessonInvitation(
                        inviter,
                        type,
                        codeHash,
                        now,
                        now.plus(EXPIRATION)
                );

        lessonInvitationRepository.save(invitation);

        return new InvitationCreateResponse(
                invitation.getId(),
                invitation.getType(),
                code,
                invitation.getCreatedAt(),
                invitation.getExpiresAt()
        );
    }

    private void validateInvitation(
            Player inviter,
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

        Player recipient = playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        String codeHash = invitationCodeGenerator.hash(
                request.code()
        );

        LessonInvitation invitation =
                lessonInvitationRepository
                        .findByCodeHash(codeHash)
                        .orElseThrow(this::invalidInvitation);

        validateAvailability(invitation);

        LessonParties parties = resolveParties(
                invitation,
                recipient
        );

        validateLesson(parties);

        Player inviter = invitation.getInviter();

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

        Long recipientId = playerRepository
                .findIdByUsername(username)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        Long inviterId = lessonInvitationRepository
                .findInviterIdByCodeHash(codeHash)
                .orElseThrow(this::invalidInvitation);

        if (recipientId.equals(inviterId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.selfConnection"
            );
        }

        // ID 순서대로 잠금을 획득한다.
        Player first = lockPlayer(
                Math.min(recipientId, inviterId)
        );

        Player second = lockPlayer(
                Math.max(recipientId, inviterId)
        );

        Player recipient = first.getId().equals(recipientId)
                ? first
                : second;

        LessonInvitation invitation =
                lessonInvitationRepository
                        .findByCodeHashForUpdate(codeHash)
                        .orElseThrow(this::invalidInvitation);

        validateAvailability(invitation);

        LessonParties parties = resolveParties(
                invitation,
                recipient
        );

        validateLesson(parties);

        Lesson lesson = lessonService.createLesson(
                parties.student().getId(),
                parties.coach().getId()
        );

        invitation.use(recipient, Instant.now());

        return new InvitationAcceptResponse(
                lesson.getId(),
                invitation.getType(),
                lesson.getStudent().getId(),
                lesson.getCoach().getId(),
                lesson.getStartedAt()
        );
    }

    private Player lockPlayer(Long playerId) {

        return playerRepository.findByIdForUpdate(playerId)
                .filter(Player::isEnabled)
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
            LessonInvitation invitation
    ) {

        if (!invitation.isAvailable(Instant.now())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.invitationUnavailable"
            );
        }
    }

    private LessonParties resolveParties(
            LessonInvitation invitation,
            Player recipient
    ) {

        Player inviter = invitation.getInviter();

        if (!inviter.isEnabled() || !recipient.isEnabled()) {
            throw invalidInvitation();
        }

        if (inviter.getId().equals(recipient.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.connection.selfConnection"
            );
        }

        return switch (invitation.getType()) {
            case INVITE_COACH -> new LessonParties(
                    inviter,
                    recipient
            );

            case INVITE_STUDENT -> new LessonParties(
                    recipient,
                    inviter
            );
        };
    }

    private void validateLesson(LessonParties parties) {

        if (hasActiveLesson(parties.student().getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.lesson.alreadyActive"
            );
        }
    }

    private boolean hasActiveLesson(Long studentId) {

        return lessonRepository.existsByStudent_IdAndStatus(
                studentId,
                LessonStatus.ACTIVE
        );
    }

    private record LessonParties(
            Player student,
            Player coach
    ) {
    }

    public List<InvitationSummaryResponse> getInvitations(
            String username
    ) {

        Player inviter = playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        Instant now = Instant.now();

        return lessonInvitationRepository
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

        Player inviter = playerRepository
                .findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.userNotFound"
                ));

        LessonInvitation invitation =
                lessonInvitationRepository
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
            LessonInvitation invitation,
            Instant now
    ) {

        Player usedBy = invitation.getUsedBy();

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
