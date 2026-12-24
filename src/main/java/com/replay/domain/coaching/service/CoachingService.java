package com.replay.domain.coaching.service;

import com.replay.domain.coaching.dto.CoachingDtos.*;
import com.replay.domain.coaching.entity.*;
import com.replay.domain.coaching.repository.*;
import com.replay.domain.roster.dto.RosterDtos.PlayerSummary;
import com.replay.domain.roster.entity.RosterConnection;
import com.replay.domain.roster.repository.RosterConnectionRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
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
    private final RosterConnectionRepository rosterConnectionRepository;
    private final PlayerRepository playerRepository;

    // 코칭 관계 요청

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse request(
            String username,
            CreateRequest request
    ) {

        validateRequestType(request.type());

        Long playerId = getPlayerId(username);

        RosterConnection rosterConnection =
                lockRosterConnection(request.rosterConnectionId(), playerId);

        Player sender = rosterConnection.getOtherPlayer(
                rosterConnection.getOtherPlayer(playerId).getId()
        );

        Player recipient = rosterConnection.getOtherPlayer(playerId);

        validateRosterConnection(rosterConnection);
        requireEnabled(sender);
        requireEnabled(recipient);

        CoachingRequest coachingRequest = new CoachingRequest(
                rosterConnection,
                sender,
                recipient,
                request.type()
        );

        validateRelationship(
                rosterConnection.getId(),
                coachingRequest.getStudentId()
        );

        if (requestRepository.existsByRosterConnection_IdAndStatus(
                rosterConnection.getId(),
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

        Long playerId = getPlayerId(username);

        Long rosterConnectionId = findRequestRosterConnectionId(
                requestId,
                playerId
        );

        RosterConnection rosterConnection =
                lockRosterConnection(rosterConnectionId, playerId);

        CoachingRequest request = lockRequest(requestId);

        validateRecipient(request, playerId);
        validatePending(request);
        validateRequestType(request.getType());
        validateRosterConnection(rosterConnection);

        requireEnabled(request.getSender());
        requireEnabled(request.getRecipient());

        validateRelationship(
                rosterConnectionId,
                request.getStudentId()
        );

        Player coach = rosterConnection.getOtherPlayer(
                request.getStudentId()
        );

        Player student = rosterConnection.getOtherPlayer(
                request.getCoachId()
        );

        CoachingRelationship relationship =
                relationshipRepository.save(
                        new CoachingRelationship(
                                rosterConnection,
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

        Long playerId = getPlayerId(username);

        lockRosterConnection(
                findRequestRosterConnectionId(requestId, playerId),
                playerId
        );

        CoachingRequest request = lockRequest(requestId);

        validateRecipient(request, playerId);
        validatePending(request);

        request.reject();
    }

    // 요청 취소

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(String username, Long requestId) {

        Long playerId = getPlayerId(username);

        lockRosterConnection(
                findRequestRosterConnectionId(requestId, playerId),
                playerId
        );

        CoachingRequest request = lockRequest(requestId);

        if (!request.getSender().getId().equals(playerId)) {
            throw requestNotFound();
        }

        validatePending(request);

        request.cancel();
    }

    // 코칭 관계 종료, Connection은 유지

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void end(String username, Long relationshipId) {

        Long playerId = getPlayerId(username);

        Long rosterConnectionId = relationshipRepository
                .findRosterConnectionId(relationshipId, playerId)
                .orElseThrow(this::relationshipNotFound);

        lockRosterConnection(rosterConnectionId, playerId);

        CoachingRelationship relationship =
                relationshipRepository
                        .findByIdForUpdate(relationshipId)
                        .orElseThrow(this::relationshipNotFound);

        relationship.end();
    }

    // RosterConnection 종료 시 호출
    // 호출자가 사용자 및 RosterConnection 행을 잠근 상태여야 함

    @Transactional(propagation = Propagation.MANDATORY)
    public void endForConnection(Long rosterConnectionId) {

        relationshipRepository
                .findAllByRosterConnection_IdAndEndedAtIsNull(rosterConnectionId)
                .forEach(CoachingRelationship::end);

        requestRepository
                .findAllByRosterConnection_IdAndStatus(
                        rosterConnectionId,
                        CoachingRequestStatus.PENDING
                )
                .forEach(CoachingRequest::cancel);
    }

    // 내 코치 및 수강생 조회

    public MyCoachingResponse getMyCoaching(String username) {

        Long playerId = getEnabledPlayerId(username);

        RelationshipResponse learning = relationshipRepository
                .findByStudent_IdAndEndedAtIsNull(playerId)
                .map(this::toRelationshipResponse)
                .orElse(null);

        List<RelationshipResponse> teaching = relationshipRepository
                .findAllByCoach_IdAndEndedAtIsNullOrderByStartedAtDesc(playerId)
                .stream()
                .map(this::toRelationshipResponse)
                .toList();

        return new MyCoachingResponse(learning, teaching);
    }

    public List<RequestResponse> getReceived(String username) {

        return requestRepository
                .findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
                        getEnabledPlayerId(username),
                        CoachingRequestStatus.PENDING
                )
                .stream()
                .map(this::toRequestResponse)
                .toList();
    }

    public List<RequestResponse> getSent(String username) {

        return requestRepository
                .findAllBySender_IdAndStatusOrderByCreatedAtDesc(
                        getEnabledPlayerId(username),
                        CoachingRequestStatus.PENDING
                )
                .stream()
                .map(this::toRequestResponse)
                .toList();
    }

    public CountResponse getPendingCount(String username) {

        return new CountResponse(
                requestRepository.countByRecipient_IdAndStatus(
                        getEnabledPlayerId(username),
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
            Long rosterConnectionId,
            Long studentId
    ) {

        if (relationshipRepository
                .existsByStudent_IdAndEndedAtIsNull(studentId)) {

            throw error(HttpStatus.CONFLICT, "alreadyLearning");
        }

        if (relationshipRepository
                .existsByRosterConnection_IdAndEndedAtIsNull(rosterConnectionId)) {

            throw error(HttpStatus.CONFLICT, "alreadyCoaching");
        }
    }

    private void validateRosterConnection(RosterConnection rosterConnection) {

        if (!rosterConnection.isActive()) {
            throw error(HttpStatus.CONFLICT, "inactiveConnection");
        }
    }

    private void validateRecipient(
            CoachingRequest request,
            Long playerId
    ) {

        if (!request.getRecipient().getId().equals(playerId)) {
            throw requestNotFound();
        }
    }

    private void validatePending(CoachingRequest request) {

        if (!request.isPending()) {
            throw error(HttpStatus.CONFLICT, "notPending");
        }
    }

    // 사용자 → RosterConnection 순서로 잠금 획득

    private RosterConnection lockRosterConnection(
            Long rosterConnectionId,
            Long playerId
    ) {

        var participants = rosterConnectionRepository
                .findParticipantIds(rosterConnectionId, playerId)
                .orElseThrow(this::connectionNotFound);

        Long firstId = participants.getFirstId();
        Long secondId = participants.getSecondId();

        Player first = lockPlayer(Math.min(firstId, secondId));
        Player second = lockPlayer(Math.max(firstId, secondId));

        requireEnabled(
                first.getId().equals(playerId) ? first : second
        );

        return rosterConnectionRepository
                .findByIdForUpdate(rosterConnectionId)
                .filter(rosterConnection -> rosterConnection.includes(playerId))
                .orElseThrow(this::connectionNotFound);
    }

    private Long findRequestRosterConnectionId(
            Long requestId,
            Long playerId
    ) {

        return requestRepository
                .findRosterConnectionId(requestId, playerId)
                .orElseThrow(this::requestNotFound);
    }

    private CoachingRequest lockRequest(Long requestId) {

        return requestRepository
                .findByIdForUpdate(requestId)
                .orElseThrow(this::requestNotFound);
    }

    private Long getPlayerId(String username) {

        return playerRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);
    }

    private Long getEnabledPlayerId(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .map(Player::getId)
                .orElseThrow(this::userNotFound);
    }

    private Player lockPlayer(Long playerId) {

        return playerRepository.findByIdForUpdate(playerId)
                .orElseThrow(this::userNotFound);
    }

    private void requireEnabled(Player player) {

        if (!player.isEnabled()) {
            throw userNotFound();
        }
    }

    // DTO 변환

    private PlayerSummary toPlayerSummary(Player player) {

        return new PlayerSummary(
                player.getId(),
                player.getUsername(),
                player.getNickname(),
                null
        );
    }

    private RequestResponse toRequestResponse(
            CoachingRequest request
    ) {

        return new RequestResponse(
                request.getId(),
                request.getRosterConnection().getId(),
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
                relationship.getRosterConnection().getId(),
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
