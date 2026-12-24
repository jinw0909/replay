package com.replay.domain.roster.service;

import com.replay.domain.roster.dto.PlayerRelationshipResponse;
import com.replay.domain.roster.dto.PlayerRelationshipResponse.*;
import com.replay.domain.roster.entity.RosterConnection;
import com.replay.domain.roster.entity.RosterRequestStatus;
import com.replay.domain.roster.repository.RosterConnectionRepository;
import com.replay.domain.roster.repository.RosterRequestRepository;
import com.replay.domain.coaching.entity.CoachingRequestStatus;
import com.replay.domain.coaching.repository.CoachingRelationshipRepository;
import com.replay.domain.coaching.repository.CoachingRequestRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerRelationshipQueryService {

    private final PlayerRepository playerRepository;
    private final RosterConnectionRepository rosterConnectionRepository;
    private final RosterRequestRepository rosterRequestRepository;
    private final CoachingRelationshipRepository coachingRelationshipRepository;
    private final CoachingRequestRepository coachingRequestRepository;

    public PlayerRelationshipResponse getRelationship(
            String username,
            String targetUsername
    ) {

        Player me = findUser(username);
        Player target = findUser(targetUsername);

        Long myId = me.getId();
        Long targetId = target.getId();

        if (myId.equals(targetId)) {
            return empty(
                    targetId,
                    true,
                    RosterConnectionState.NONE,
                    null
            );
        }

        var rosterConnection = rosterConnectionRepository
                .findByPlayerLow_IdAndPlayerHigh_Id(
                        Math.min(myId, targetId),
                        Math.max(myId, targetId)
                )
                .filter(RosterConnection::isActive)
                .orElse(null);

        if (rosterConnection == null) {

            var sent = rosterRequestRepository
                    .findBySender_IdAndRecipient_IdAndStatus(
                            myId,
                            targetId,
                            RosterRequestStatus.PENDING
                    );

            if (sent.isPresent()) {
                return empty(
                        targetId,
                        false,
                        RosterConnectionState.SENT,
                        sent.get().getId()
                );
            }

            var received = rosterRequestRepository
                    .findBySender_IdAndRecipient_IdAndStatus(
                            targetId,
                            myId,
                            RosterRequestStatus.PENDING
                    );

            if (received.isPresent()) {
                return empty(
                        targetId,
                        false,
                        RosterConnectionState.RECEIVED,
                        received.get().getId()
                );
            }

            return empty(
                    targetId,
                    false,
                    RosterConnectionState.NONE,
                    null
            );
        }

        Long rosterConnectionId = rosterConnection.getId();

        var coaching = coachingRelationshipRepository
                .findAllByRosterConnection_IdAndEndedAtIsNull(rosterConnectionId)
                .stream()
                .findFirst()
                .orElse(null);

        if (coaching != null) {

            CoachingState state =
                    coaching.getCoach().getId().equals(targetId)
                        ? CoachingState.COACH
                        : CoachingState.STUDENT;

            return new PlayerRelationshipResponse(
                    targetId,
                    false,
                    rosterConnectionId,
                    RosterConnectionState.CONNECTED,
                    null,
                    state,
                    null,
                    null,
                    coaching.getId(),
                    false
            );
        }

        var request = coachingRequestRepository
                .findByRosterConnection_IdAndStatus(
                        rosterConnectionId,
                        CoachingRequestStatus.PENDING
                )
                .orElse(null);

        if (request != null) {

            CoachingState state =
                    request.getSender().getId().equals(myId)
                        ? CoachingState.SENT
                        : CoachingState.RECEIVED;

            return new PlayerRelationshipResponse(
                    targetId,
                    false,
                    rosterConnectionId,
                    RosterConnectionState.CONNECTED,
                    null,
                    state,
                    request.getId(),
                    request.getType(),
                    null,
                    false
            );
        }

        boolean canInviteCoach = !coachingRelationshipRepository
                .existsByStudent_IdAndEndedAtIsNull(myId);

        return new PlayerRelationshipResponse(
                targetId,
                false,
                rosterConnectionId,
                RosterConnectionState.CONNECTED,
                null,
                CoachingState.NONE,
                null,
                null,
                null,
                canInviteCoach
        );
    }

    private PlayerRelationshipResponse empty(
            Long playerId,
            boolean self,
            RosterConnectionState state,
            Long requestId
    ) {

        return new PlayerRelationshipResponse(
                playerId,
                self,
                null,
                state,
                requestId,
                CoachingState.NONE,
                null,
                null,
                null,
                false
        );
    }

    private Player findUser(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.roster.playerNotFound"
                ));
    }
}
