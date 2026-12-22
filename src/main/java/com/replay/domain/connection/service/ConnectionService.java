package com.replay.domain.connection.service;

import com.replay.domain.connection.dto.ConnectionDtos.*;
import com.replay.domain.coaching.service.CoachingService;
import com.replay.domain.connection.entity.*;
import com.replay.domain.connection.repository.*;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.infra.storage.s3.S3Service;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConnectionService {

    private final ConnectionRepository connectionRepository;
    private final CoachingService coachingService;
    private final ConnectionRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final S3Service s3Service;

    // 연결 요청

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse request(
            String username,
            CreateRequest request
    ) {

        Long senderId = getUserId(username);
        Long recipientId = request.recipientId();

        Map<Long, User> users =
                lockPair(senderId, recipientId);

        User sender = requireEnabled(users.get(senderId));

        User recipient = requireEnabled(users.get(recipientId));

        if (findConnection(senderId, recipientId)
                .filter(Connection::isActive)
                .isPresent()) {

            throw error(
                    HttpStatus.CONFLICT,
                    "alreadyConnected"
            );
        }

        if (hasPendingRequest(senderId, recipientId)
                || hasPendingRequest(recipientId, senderId)) {

            throw error(
                    HttpStatus.CONFLICT,
                    "duplicateRequest"
            );
        }

        ConnectionRequest connectionRequest =
                requestRepository.save(
                        new ConnectionRequest(sender, recipient)
                );

        return toRequestResponse(connectionRequest);
    }

    // 연결 수락

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse accept(
            String username,
            Long requestId
    ) {

        Long userId = getUserId(username);

        var participants = requestRepository
                .findRecipientParticipantIds(requestId, userId)
                .orElseThrow(this::requestNotFound);

        Long senderId = participants.getSenderId();
        Long recipientId = participants.getRecipientId();

        Map<Long, User> users =
                lockPair(senderId, recipientId);

        User sender = requireEnabled(users.get(senderId));
        User recipient = requireEnabled(users.get(recipientId));

        ConnectionRequest request = lockRequest(requestId);

        validateRecipient(request, userId);
        validatePending(request);

        Connection connection = findConnection(
                senderId,
                recipientId
        ).orElse(null);

        if (connection == null) {

            connection = connectionRepository.save(
                    new Connection(sender, recipient)
            );

        } else {

            if (connection.isActive()) {
                throw error(
                        HttpStatus.CONFLICT,
                        "alreadyConnected"
                );
            }

            connection.reactivate();
        }

        request.accept(connection);

        return toRequestResponse(request);
    }

    // 연결 요청 거절

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(
            String username,
            Long requestId
    ) {

        Long userId = getUserId(username);

        requireEnabled(lockUser(userId));

        ConnectionRequest request = lockRequest(requestId);

        validateRecipient(request, userId);
        validatePending(request);

        request.reject();
    }

    // 연결 요청 취소

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(
            String username,
            Long requestId
    ) {

        Long userId = getUserId(username);

        requireEnabled(lockUser(userId));

        ConnectionRequest request = lockRequest(requestId);

        if (!request.getSender().getId().equals(userId)) {
            throw requestNotFound();
        }

        validatePending(request);

        request.cancel();
    }

    // 연결 종료

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void end(
            String username,
            Long connectionId
    ) {

        Long userId = getUserId(username);

        var participants = connectionRepository
                .findParticipantIds(connectionId, userId)
                .orElseThrow(this::connectionNotFound);

        Map<Long, User> users = lockPair(
                participants.getFirstId(),
                participants.getSecondId()
        );

        requireEnabled(users.get(userId));

        Connection connection = connectionRepository
                .findByIdForUpdate(connectionId)
                .orElseThrow(this::connectionNotFound);

        if (!connection.includes(userId)) {
            throw connectionNotFound();
        }

        coachingService.endForConnection(connectionId);

        connection.end();
    }

    // 내 연결 목록

    public List<ConnectionResponse> getConnections(
            String username
    ) {

        Long userId = getEnabledUserId(username);

        List<Connection> connections =
                connectionRepository.findActiveByUserId(userId);

        Set<Long> userIds = connections.stream()
                .map(connection ->
                        connection.getOtherUser(userId).getId()
                )
                .collect(Collectors.toSet());

        Map<Long, String> images = getProfileImages(userIds);

        return connections.stream()
                .map(connection -> new ConnectionResponse(
                        connection.getId(),
                        toPlayerSummary(
                                connection.getOtherUser(userId),
                                images
                        ),
                        connection.getConnectedAt()
                ))
                .toList();
    }

    // 받은 요청

    public List<RequestResponse> getReceived(String username) {

        Long userId = getEnabledUserId(username);

        return toRequestResponses(
                requestRepository
                        .findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
                                userId,
                                ConnectionRequestStatus.PENDING
                        )
        );
    }

    // 보낸 요청

    public List<RequestResponse> getSent(String username) {

        Long userId = getEnabledUserId(username);

        return toRequestResponses(
                requestRepository
                        .findAllBySender_IdAndStatusOrderByCreatedAtDesc(
                                userId,
                                ConnectionRequestStatus.PENDING
                        )
        );
    }

    // 미처리 요청 수

    public CountResponse getPendingCount(String username) {

        Long userId = getEnabledUserId(username);

        return new CountResponse(
                requestRepository.countByRecipient_IdAndStatus(
                        userId,
                        ConnectionRequestStatus.PENDING
                )
        );
    }

    // 공통 조회 및 검증

    private Optional<Connection> findConnection(
            Long firstId,
            Long secondId
    ) {

        return connectionRepository
                .findByUserLow_IdAndUserHigh_Id(
                        Math.min(firstId, secondId),
                        Math.max(firstId, secondId)
                );
    }

    private boolean hasPendingRequest(
            Long senderId,
            Long recipientId
    ) {

        return requestRepository
                .existsBySender_IdAndRecipient_IdAndStatus(
                        senderId,
                        recipientId,
                        ConnectionRequestStatus.PENDING
                );
    }

    private ConnectionRequest lockRequest(Long requestId) {

        return requestRepository
                .findByIdForUpdate(requestId)
                .orElseThrow(this::requestNotFound);
    }

    private void validateRecipient(
            ConnectionRequest request,
            Long userId
    ) {

        if (!request.getRecipient().getId().equals(userId)) {
            throw requestNotFound();
        }
    }

    private void validatePending(ConnectionRequest request) {

        if (!request.isPending()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "requestNotPending"
            );
        }
    }

    // 사용자 조회 및 잠금

    private Long getUserId(String username) {

        return userRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);
    }

    private Long getEnabledUserId(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .map(User::getId)
                .orElseThrow(this::userNotFound);
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(this::userNotFound);
    }

    private User requireEnabled(User user) {

        if (!user.isEnabled()) {
            throw userNotFound();
        }

        return user;
    }

    private Map<Long, User> lockPair(
            Long firstId,
            Long secondId
    ) {

        if (firstId.equals(secondId)) {
            throw error(
                    HttpStatus.CONFLICT,
                    "selfConnection"
            );
        }

        User first = lockUser(Math.min(firstId, secondId));
        User second = lockUser(Math.max(firstId, secondId));

        return Map.of(
                first.getId(), first,
                second.getId(), second
        );
    }

    // DTO 변환

    private Map<Long, String> getProfileImages(
            Set<Long> userIds
    ) {

        if (userIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> images = new HashMap<>();

        userProfileRepository.findAllById(userIds)
                .forEach(profile -> {

                    String imageUrl =
                            s3Service.presignOptionalImage(
                                    profile.getProfileImageKey()
                            );

                    if (imageUrl != null) {
                        images.put(
                                profile.getUserId(),
                                imageUrl
                        );
                    }
                });

        return images;
    }

    private PlayerSummary toPlayerSummary(
            User user,
            Map<Long, String> images
    ) {

        return new PlayerSummary(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                images.get(user.getId())
        );
    }

    private List<RequestResponse> toRequestResponses(
            List<ConnectionRequest> requests
    ) {

        Set<Long> userIds = new HashSet<>();

        requests.forEach(request -> {
            userIds.add(request.getSender().getId());
            userIds.add(request.getRecipient().getId());
        });

        Map<Long, String> images = getProfileImages(userIds);

        return requests.stream()
                .map(request -> toRequestResponse(request, images))
                .toList();
    }

    private RequestResponse toRequestResponse(
            ConnectionRequest request
    ) {
        return toRequestResponse(request, Map.of());
    }

    private RequestResponse toRequestResponse(
            ConnectionRequest request,
            Map<Long, String> images
    ) {

        return new RequestResponse(
                request.getId(),
                request.getConnection() == null
                        ? null
                        : request.getConnection().getId(),
                toPlayerSummary(request.getSender(), images),
                toPlayerSummary(request.getRecipient(), images),
                request.getStatus(),
                request.getCreatedAt(),
                request.getResolvedAt()
        );
    }

    // 오류 처리

    private ApiException userNotFound() {
        return error(HttpStatus.NOT_FOUND, "playerNotFound");
    }

    private ApiException requestNotFound() {
        return error(HttpStatus.NOT_FOUND, "requestNotFound");
    }

    private ApiException connectionNotFound() {
        return error(HttpStatus.NOT_FOUND, "connectionNotFound");
    }

    private ApiException error(HttpStatus status, String key) {

        return new ApiException(
                status,
                "error.player.connection." + key
        );
    }
}
