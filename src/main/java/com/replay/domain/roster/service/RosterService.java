package com.replay.domain.roster.service;

import com.replay.domain.roster.dto.RosterDtos.*;
import com.replay.domain.coaching.service.CoachingService;
import com.replay.domain.roster.entity.*;
import com.replay.domain.roster.repository.*;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerProfileRepository;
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
public class RosterService {

    private final RosterConnectionRepository rosterConnectionRepository;
    private final CoachingService coachingService;
    private final RosterRequestRepository requestRepository;
    private final PlayerRepository playerRepository;
    private final PlayerProfileRepository playerProfileRepository;
    private final S3Service s3Service;

    // 연결 요청

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse request(
            String username,
            CreateRequest request
    ) {

        Long senderId = getPlayerId(username);
        Long recipientId = request.recipientId();

        Map<Long, Player> players =
                lockPair(senderId, recipientId);

        Player sender = requireEnabled(players.get(senderId));

        Player recipient = requireEnabled(players.get(recipientId));

        if (findRosterConnection(senderId, recipientId)
                .filter(RosterConnection::isActive)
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

        RosterRequest connectionRequest =
                requestRepository.save(
                        new RosterRequest(sender, recipient)
                );

        return toRequestResponse(connectionRequest);
    }

    // 연결 수락

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RequestResponse accept(
            String username,
            Long requestId
    ) {

        Long playerId = getPlayerId(username);

        var participants = requestRepository
                .findRecipientParticipantIds(requestId, playerId)
                .orElseThrow(this::requestNotFound);

        Long senderId = participants.getSenderId();
        Long recipientId = participants.getRecipientId();

        Map<Long, Player> players =
                lockPair(senderId, recipientId);

        Player sender = requireEnabled(players.get(senderId));
        Player recipient = requireEnabled(players.get(recipientId));

        RosterRequest request = lockRequest(requestId);

        validateRecipient(request, playerId);
        validatePending(request);

        RosterConnection rosterConnection = findRosterConnection(
                senderId,
                recipientId
        ).orElse(null);

        if (rosterConnection == null) {

            rosterConnection = rosterConnectionRepository.save(
                    new RosterConnection(sender, recipient)
            );

        } else {

            if (rosterConnection.isActive()) {
                throw error(
                        HttpStatus.CONFLICT,
                        "alreadyConnected"
                );
            }

            rosterConnection.reactivate();
        }

        request.accept(rosterConnection);

        return toRequestResponse(request);
    }

    // 연결 요청 거절

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void reject(
            String username,
            Long requestId
    ) {

        Long playerId = getPlayerId(username);

        requireEnabled(lockPlayer(playerId));

        RosterRequest request = lockRequest(requestId);

        validateRecipient(request, playerId);
        validatePending(request);

        request.reject();
    }

    // 연결 요청 취소

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancel(
            String username,
            Long requestId
    ) {

        Long playerId = getPlayerId(username);

        requireEnabled(lockPlayer(playerId));

        RosterRequest request = lockRequest(requestId);

        if (!request.getSender().getId().equals(playerId)) {
            throw requestNotFound();
        }

        validatePending(request);

        request.cancel();
    }

    // 연결 종료

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void end(
            String username,
            Long rosterConnectionId
    ) {

        Long playerId = getPlayerId(username);

        var participants = rosterConnectionRepository
                .findParticipantIds(rosterConnectionId, playerId)
                .orElseThrow(this::connectionNotFound);

        Map<Long, Player> players = lockPair(
                participants.getFirstId(),
                participants.getSecondId()
        );

        requireEnabled(players.get(playerId));

        RosterConnection rosterConnection = rosterConnectionRepository
                .findByIdForUpdate(rosterConnectionId)
                .orElseThrow(this::connectionNotFound);

        if (!rosterConnection.includes(playerId)) {
            throw connectionNotFound();
        }

        coachingService.endForConnection(rosterConnectionId);

        rosterConnection.end();
    }

    // 내 연결 목록

    public List<RosterConnectionResponse> getRosterConnections(
            String username
    ) {

        Long playerId = getEnabledPlayerId(username);

        List<RosterConnection> connections =
                rosterConnectionRepository.findActiveByPlayerId(playerId);

        Set<Long> playerIds = connections.stream()
                .map(rosterConnection ->
                        rosterConnection.getOtherPlayer(playerId).getId()
                )
                .collect(Collectors.toSet());

        Map<Long, String> images = getProfileImages(playerIds);

        return connections.stream()
                .map(rosterConnection -> new RosterConnectionResponse(
                        rosterConnection.getId(),
                        toPlayerSummary(
                                rosterConnection.getOtherPlayer(playerId),
                                images
                        ),
                        rosterConnection.getConnectedAt()
                ))
                .toList();
    }

    // 받은 요청

    public List<RequestResponse> getReceived(String username) {

        Long playerId = getEnabledPlayerId(username);

        return toRequestResponses(
                requestRepository
                        .findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
                                playerId,
                                RosterRequestStatus.PENDING
                        )
        );
    }

    // 보낸 요청

    public List<RequestResponse> getSent(String username) {

        Long playerId = getEnabledPlayerId(username);

        return toRequestResponses(
                requestRepository
                        .findAllBySender_IdAndStatusOrderByCreatedAtDesc(
                                playerId,
                                RosterRequestStatus.PENDING
                        )
        );
    }

    // 미처리 요청 수

    public CountResponse getPendingCount(String username) {

        Long playerId = getEnabledPlayerId(username);

        return new CountResponse(
                requestRepository.countByRecipient_IdAndStatus(
                        playerId,
                        RosterRequestStatus.PENDING
                )
        );
    }

    // 공통 조회 및 검증

    private Optional<RosterConnection> findRosterConnection(
            Long firstId,
            Long secondId
    ) {

        return rosterConnectionRepository
                .findByPlayerLow_IdAndPlayerHigh_Id(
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
                        RosterRequestStatus.PENDING
                );
    }

    private RosterRequest lockRequest(Long requestId) {

        return requestRepository
                .findByIdForUpdate(requestId)
                .orElseThrow(this::requestNotFound);
    }

    private void validateRecipient(
            RosterRequest request,
            Long playerId
    ) {

        if (!request.getRecipient().getId().equals(playerId)) {
            throw requestNotFound();
        }
    }

    private void validatePending(RosterRequest request) {

        if (!request.isPending()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "requestNotPending"
            );
        }
    }

    // 사용자 조회 및 잠금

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

    private Player requireEnabled(Player player) {

        if (!player.isEnabled()) {
            throw userNotFound();
        }

        return player;
    }

    private Map<Long, Player> lockPair(
            Long firstId,
            Long secondId
    ) {

        if (firstId.equals(secondId)) {
            throw error(
                    HttpStatus.CONFLICT,
                    "selfConnection"
            );
        }

        Player first = lockPlayer(Math.min(firstId, secondId));
        Player second = lockPlayer(Math.max(firstId, secondId));

        return Map.of(
                first.getId(), first,
                second.getId(), second
        );
    }

    // DTO 변환

    private Map<Long, String> getProfileImages(
            Set<Long> playerIds
    ) {

        if (playerIds.isEmpty()) {
            return Map.of();
        }

        Map<Long, String> images = new HashMap<>();

        playerProfileRepository.findAllById(playerIds)
                .forEach(profile -> {

                    String imageUrl =
                            s3Service.presignOptionalImage(
                                    profile.getProfileImageKey()
                            );

                    if (imageUrl != null) {
                        images.put(
                                profile.getPlayerId(),
                                imageUrl
                        );
                    }
                });

        return images;
    }

    private PlayerSummary toPlayerSummary(
            Player player,
            Map<Long, String> images
    ) {

        return new PlayerSummary(
                player.getId(),
                player.getUsername(),
                player.getNickname(),
                images.get(player.getId())
        );
    }

    private List<RequestResponse> toRequestResponses(
            List<RosterRequest> requests
    ) {

        Set<Long> playerIds = new HashSet<>();

        requests.forEach(request -> {
            playerIds.add(request.getSender().getId());
            playerIds.add(request.getRecipient().getId());
        });

        Map<Long, String> images = getProfileImages(playerIds);

        return requests.stream()
                .map(request -> toRequestResponse(request, images))
                .toList();
    }

    private RequestResponse toRequestResponse(
            RosterRequest request
    ) {
        return toRequestResponse(request, Map.of());
    }

    private RequestResponse toRequestResponse(
            RosterRequest request,
            Map<Long, String> images
    ) {

        return new RequestResponse(
                request.getId(),
                request.getRosterConnection() == null
                        ? null
                        : request.getRosterConnection().getId(),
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
                "error.roster." + key
        );
    }
}
