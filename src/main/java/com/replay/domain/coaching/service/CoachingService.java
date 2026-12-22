package com.replay.domain.coaching.service;

import com.replay.domain.coaching.dto.CoachingDtos.*;
import com.replay.domain.coaching.entity.*;
import com.replay.domain.coaching.repository.*;
import com.replay.domain.connection.dto.ConnectionDtos.PlayerSummary;
import com.replay.domain.connection.entity.Connection;
import com.replay.domain.connection.repository.ConnectionRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CoachingService {

    private final CoachingRelationshipRepository relationshipRepository;
    private final CoachingRequestRepository requestRepository;
    private final ConnectionRepository connectionRepository;
    private final UserRepository userRepository;

    // 코칭 관계 요청

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse request(
            String username,
            CreateRequest request
    ) {

        validateRequestType(request.type());

        Long userId = getUserId(username);

        Connection connection =
                lockConnection(request.connectionId(), userId);

        User sender = connection.getOtherUser(
                connection.getOtherUser(userId).getId()
        );

        User recipient = connection.getOtherUser(userId);

        validateConnection(connection);
        requireEnabled(sender);
        requireEnabled(recipient);

        CoachingRequest coachingRequest = new CoachingRequest(
                connection,
                sender,
                recipient,
                request.type()
        );

        validateRelationship(
                connection.getId(),
                coachingRequest.getStudentId()
        );

        if (requestRepository.existsByConnection_IdAndStatus(
                connection.getId(),
                CoachingRequestStatus.PENDING
        )) {
            throw error(HttpStatus.CONFLICT, "duplicateRequest");
        }

        requestRepository.save(coachingRequest);

        return toRequestResponse(coachingRequest);
    }

    // 코칭 관계 수락

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse accept(
            String username,
            Long requestId
    ) {

        Long userId = getUserId(username);

        Long connectionId = findRequestConnectionId(
                requestId,
                userId
        );

        Connection connection =
                lockConnection(connectionId, userId);

        CoachingRequest request = lockRequest(requestId);

        validateRecipient(request, userId);
        validatePending(request);
        validateRequestType(request.getType());
        validateConnection(connection);

        requireEnabled(request.getSender());
        requireEnabled(request.getRecipient());

        validateRelationship(
                connectionId,
                request.getStudentId()
        );

        User coach = connection.getOtherUser(
                request.getStudentId()
        );

        User student = connection.getOtherUser(
                request.getCoachId()
        );

        CoachingRelationship relationship =
                relationshipRepository.save(
                        new CoachingRelationship(
                                connection,
                                coach,
                                student
                        )
                );

        request.accept(relationship);

        return toRequestResponse(request);
    }

    // 요청 거절

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(String username, Long requestId) {

        Long userId = getUserId(username);

        lockConnection(
                findRequestConnectionId(requestId, userId),
                userId
        );

        CoachingRequest request = lockRequest(requestId);

        validateRecipient(request, userId);
        validatePending(request);

        request.reject();
    }

    // 요청 취소

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(String username, Long requestId) {

        Long userId = getUserId(username);

        lockConnection(
                findRequestConnectionId(requestId, userId),
                userId
        );

        CoachingRequest request = lockRequest(requestId);

        if (!request.getSender().getId().equals(userId)) {
            throw requestNotFound();
        }

        validatePending(request);

        request.cancel();
    }

    // 코칭 관계 종료, Connection은 유지

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void end(String username, Long relationshipId) {

        Long userId = getUserId(username);

        Long connectionId = relationshipRepository
                .findConnectionId(relationshipId, userId)
                .orElseThrow(this::relationshipNotFound);

        lockConnection(connectionId, userId);

        CoachingRelationship relationship =
                relationshipRepository
                        .findByIdForUpdate(relationshipId)
                        .orElseThrow(this::relationshipNotFound);

        relationship.end();
    }

    // Connection 종료 시 호출
    // 호출자가 사용자 및 Connection 행을 잠근 상태여야 함

    @Transactional(propagation = Propagation.MANDATORY)
    public void endForConnection(Long connectionId) {

        relationshipRepository
                .findAllByConnection_IdAndEndedAtIsNull(connectionId)
                .forEach(CoachingRelationship::end);

        requestRepository
                .findAllByConnection_IdAndStatus(
                        connectionId,
                        CoachingRequestStatus.PENDING
                )
                .forEach(CoachingRequest::cancel);
    }

    // 내 코치 및 수강생 조회

    public MyCoachingResponse getMyCoaching(String username) {

        Long userId = getEnabledUserId(username);

        RelationshipResponse learning = relationshipRepository
                .findByStudent_IdAndEndedAtIsNull(userId)
                .map(this::toRelationshipResponse)
                .orElse(null);

        List<RelationshipResponse> teaching = relationshipRepository
                .findAllByCoach_IdAndEndedAtIsNullOrderByStartedAtDesc(userId)
                .stream()
                .map(this::toRelationshipResponse)
                .toList();

        return new MyCoachingResponse(learning, teaching);
    }

    public List<RequestResponse> getReceived(String username) {

        return requestRepository
                .findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
                        getEnabledUserId(username),
                        CoachingRequestStatus.PENDING
                )
                .stream()
                .map(this::toRequestResponse)
                .toList();
    }

    public List<RequestResponse> getSent(String username) {

        return requestRepository
                .findAllBySender_IdAndStatusOrderByCreatedAtDesc(
                        getEnabledUserId(username),
                        CoachingRequestStatus.PENDING
                )
                .stream()
                .map(this::toRequestResponse)
                .toList();
    }

    public CountResponse getPendingCount(String username) {

        return new CountResponse(
                requestRepository.countByRecipient_IdAndStatus(
                        getEnabledUserId(username),
                        CoachingRequestStatus.PENDING
                )
        );
    }

    // 검증

    private void validateRequestType(CoachingRequestType type) {

        if (type != CoachingRequestType.INVITE_COACH) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "unsupportedRequestType"
            );
        }
    }

    private void validateRelationship(
            Long connectionId,
            Long studentId
    ) {

        if (relationshipRepository
                .existsByStudent_IdAndEndedAtIsNull(studentId)) {

            throw error(HttpStatus.CONFLICT, "alreadyLearning");
        }

        if (relationshipRepository
                .existsByConnection_IdAndEndedAtIsNull(connectionId)) {

            throw error(HttpStatus.CONFLICT, "alreadyCoaching");
        }
    }

    private void validateConnection(Connection connection) {

        if (!connection.isActive()) {
            throw error(HttpStatus.CONFLICT, "inactiveConnection");
        }
    }

    private void validateRecipient(
            CoachingRequest request,
            Long userId
    ) {

        if (!request.getRecipient().getId().equals(userId)) {
            throw requestNotFound();
        }
    }

    private void validatePending(CoachingRequest request) {

        if (!request.isPending()) {
            throw error(HttpStatus.CONFLICT, "notPending");
        }
    }

    // 사용자 → Connection 순서로 잠금 획득

    private Connection lockConnection(
            Long connectionId,
            Long userId
    ) {

        var participants = connectionRepository
                .findParticipantIds(connectionId, userId)
                .orElseThrow(this::connectionNotFound);

        Long firstId = participants.getFirstId();
        Long secondId = participants.getSecondId();

        User first = lockUser(Math.min(firstId, secondId));
        User second = lockUser(Math.max(firstId, secondId));

        requireEnabled(
                first.getId().equals(userId) ? first : second
        );

        return connectionRepository
                .findByIdForUpdate(connectionId)
                .filter(connection -> connection.includes(userId))
                .orElseThrow(this::connectionNotFound);
    }

    private Long findRequestConnectionId(
            Long requestId,
            Long userId
    ) {

        return requestRepository
                .findConnectionId(requestId, userId)
                .orElseThrow(this::requestNotFound);
    }

    private CoachingRequest lockRequest(Long requestId) {

        return requestRepository
                .findByIdForUpdate(requestId)
                .orElseThrow(this::requestNotFound);
    }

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

    private void requireEnabled(User user) {

        if (!user.isEnabled()) {
            throw userNotFound();
        }
    }

    // DTO 변환

    private PlayerSummary toPlayerSummary(User user) {

        return new PlayerSummary(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                null
        );
    }

    private RequestResponse toRequestResponse(
            CoachingRequest request
    ) {

        return new RequestResponse(
                request.getId(),
                request.getConnection().getId(),
                request.getRelationship() == null
                        ? null
                        : request.getRelationship().getId(),
                request.getType(),
                request.getStatus(),
                toPlayerSummary(request.getSender()),
                toPlayerSummary(request.getRecipient()),
                request.getCreatedAt(),
                request.getResolvedAt()
        );
    }

    private RelationshipResponse toRelationshipResponse(
            CoachingRelationship relationship
    ) {

        return new RelationshipResponse(
                relationship.getId(),
                relationship.getConnection().getId(),
                toPlayerSummary(relationship.getCoach()),
                toPlayerSummary(relationship.getStudent()),
                relationship.getStartedAt()
        );
    }

    private ApiException error(HttpStatus status, String key) {
        return new ApiException(status, "error.coaching." + key);
    }

    private ApiException userNotFound() {
        return error(HttpStatus.NOT_FOUND, "userNotFound");
    }

    private ApiException requestNotFound() {
        return error(HttpStatus.NOT_FOUND, "requestNotFound");
    }

    private ApiException connectionNotFound() {
        return error(HttpStatus.NOT_FOUND, "connectionNotFound");
    }

    private ApiException relationshipNotFound() {
        return error(HttpStatus.NOT_FOUND, "relationshipNotFound");
    }
}
