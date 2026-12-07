package com.replay.domain.connection.service;

import com.replay.domain.connection.dto.ConnectionSummaryResponse;
import com.replay.domain.connection.dto.ConnectionsResponse;
import com.replay.domain.connection.entity.ConnectionStatus;
import com.replay.domain.connection.entity.ConnectionType;
import com.replay.domain.connection.entity.UserConnection;
import com.replay.domain.connection.repository.UserConnectionRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.video.repository.VideoAccessGrantRepository;
import com.replay.global.exception.ApiException;

import com.replay.infra.storage.s3.S3Service;
import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserConnectionService {

    private final UserRepository userRepository;
    private final UserConnectionRepository userConnectionRepository;
    private final UserProfileRepository userProfileRepository;
    private final S3Service s3Service;
    private final VideoAccessGrantRepository videoAccessGrantRepository;

    public ConnectionsResponse getConnections(String username) {

        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(this::userNotFound);

        List<UserConnection> outgoing =
                userConnectionRepository
                        .findAllByStudent_IdAndStatusOrderByConnectedAtDesc(
                                user.getId(),
                                ConnectionStatus.ACTIVE
                        );

        List<UserConnection> incoming =
                userConnectionRepository
                        .findAllByConnectedUser_IdAndStatusOrderByConnectedAtDesc(
                                user.getId(),
                                ConnectionStatus.ACTIVE
                        );

        Map<Long, String> profileImageUrls =
                loadProfileImageUrls(outgoing, incoming);

        ConnectionSummaryResponse coach = outgoing.stream()
                .filter(UserConnection::isCoach)
                .findFirst()
                .map(connection -> toResponse(
                        connection,
                        connection.getConnectedUser(),
                        profileImageUrls
                ))
                .orElse(null);

        List<ConnectionSummaryResponse> observers =
                outgoing.stream()
                        .filter(connection ->
                                connection.getType() == ConnectionType.OBSERVER
                        )
                        .map(connection -> toResponse(
                                connection,
                                connection.getConnectedUser(),
                                profileImageUrls
                        ))
                        .toList();

        List<ConnectionSummaryResponse> students =
                incoming.stream()
                        .filter(UserConnection::isCoach)
                        .map(connection -> toResponse(
                                connection,
                                connection.getStudent(),
                                profileImageUrls
                        ))
                        .toList();

        List<ConnectionSummaryResponse> observing =
                incoming.stream()
                        .filter(connection ->
                                connection.getType() == ConnectionType.OBSERVER
                        )
                        .map(connection -> toResponse(
                                connection,
                                connection.getStudent(),
                                profileImageUrls
                        ))
                        .toList();

        return new ConnectionsResponse(
                coach,
                students,
                observers,
                observing
        );
    }

    private Map<Long, String> loadProfileImageUrls(
            List<UserConnection> outgoing,
            List<UserConnection> incoming
    ) {

        Set<Long> userIds = new HashSet<>();

        outgoing.forEach(connection ->
                userIds.add(
                        connection.getConnectedUser().getId()
                )
        );

        incoming.forEach(connection ->
                userIds.add(
                        connection.getStudent().getId()
                )
        );

        if (userIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> imageUrls = new HashMap<>();

        userProfileRepository.findAllById(userIds)
                .forEach(profile -> {

                    String imageKey =
                            profile.getProfileImageKey();

                    if (imageKey != null) {

                        imageUrls.put(
                                profile.getUserId(),
                                s3Service.presignPlayback(imageKey)
                        );
                    }
                });

        return imageUrls;
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void disconnect(
            String username,
            Long connectionId
    ) {

        Long userId = userRepository
                .findIdByUsername(username)
                .orElseThrow(this::userNotFound);

        var participants = userConnectionRepository
                .findParticipantIds(connectionId, userId)
                .orElseThrow(this::connectionNotFound);

        // 초대 수락과 동일한 순서로 사용자 행 잠금
        User first = lockUser(
                Math.min(
                        participants.getStudentId(),
                        participants.getConnectedUserId()
                )
        );

        User second = lockUser(
                Math.max(
                        participants.getStudentId(),
                        participants.getConnectedUserId()
                )
        );

        User currentUser = first.getId().equals(userId)
                ? first
                : second;

        if (!currentUser.isEnabled()) {
            throw userNotFound();
        }

        UserConnection connection =
                userConnectionRepository
                        .findByIdForUpdate(connectionId)
                        .orElseThrow(this::connectionNotFound);

        if (!connection.getStudent().getId().equals(userId)
                && !connection.getConnectedUser().getId().equals(userId)) {

            throw connectionNotFound();
        }

        if (!connection.isActive()) {
            return;
        }

        videoAccessGrantRepository.deleteAllByConnection_Id(connectionId);

        connection.disconnect();
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(this::userNotFound);
    }

    private ConnectionSummaryResponse toResponse(
            UserConnection connection,
            User counterpart,
            Map<Long, String> profileImageUrls
    ) {

        return new ConnectionSummaryResponse(
                connection.getId(),
                counterpart.getId(),
                counterpart.getUsername(),
                counterpart.getNickname(),
                connection.getType(),
                connection.getConnectedAt(),
                profileImageUrls.get(counterpart.getId())
        );
    }

    private ApiException userNotFound() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.connection.userNotFound"
        );
    }

    private ApiException connectionNotFound() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.connection.notFound"
        );
    }
}