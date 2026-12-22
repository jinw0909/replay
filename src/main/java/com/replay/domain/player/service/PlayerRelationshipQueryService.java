package com.replay.domain.player.service;

import com.replay.domain.player.dto.PlayerRelationshipResponse;
import com.replay.domain.player.dto.PlayerRelationshipResponse.*;
import com.replay.domain.connection.entity.Connection;
import com.replay.domain.connection.entity.ConnectionRequestStatus;
import com.replay.domain.connection.repository.ConnectionRepository;
import com.replay.domain.connection.repository.ConnectionRequestRepository;
import com.replay.domain.coaching.entity.CoachingRequestStatus;
import com.replay.domain.coaching.repository.CoachingRelationshipRepository;
import com.replay.domain.coaching.repository.CoachingRequestRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerRelationshipQueryService {

    private final UserRepository userRepository;
    private final ConnectionRepository connectionRepository;
    private final ConnectionRequestRepository connectionRequestRepository;
    private final CoachingRelationshipRepository coachingRelationshipRepository;
    private final CoachingRequestRepository coachingRequestRepository;

    public PlayerRelationshipResponse getRelationship(
            String username,
            String targetUsername
    ) {

        User me = findUser(username);
        User target = findUser(targetUsername);

        Long myId = me.getId();
        Long targetId = target.getId();

        if (myId.equals(targetId)) {
            return empty(
                    targetId,
                    true,
                    ConnectionState.NONE,
                    null
            );
        }

        var connection = connectionRepository
                .findByUserLow_IdAndUserHigh_Id(
                        Math.min(myId, targetId),
                        Math.max(myId, targetId)
                )
                .filter(Connection::isActive)
                .orElse(null);

        if (connection == null) {

            var sent = connectionRequestRepository
                    .findBySender_IdAndRecipient_IdAndStatus(
                            myId,
                            targetId,
                            ConnectionRequestStatus.PENDING
                    );

            if (sent.isPresent()) {
                return empty(
                        targetId,
                        false,
                        ConnectionState.SENT,
                        sent.get().getId()
                );
            }

            var received = connectionRequestRepository
                    .findBySender_IdAndRecipient_IdAndStatus(
                            targetId,
                            myId,
                            ConnectionRequestStatus.PENDING
                    );

            if (received.isPresent()) {
                return empty(
                        targetId,
                        false,
                        ConnectionState.RECEIVED,
                        received.get().getId()
                );
            }

            return empty(
                    targetId,
                    false,
                    ConnectionState.NONE,
                    null
            );
        }

        Long connectionId = connection.getId();

        var coaching = coachingRelationshipRepository
                .findAllByConnection_IdAndEndedAtIsNull(connectionId)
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
                    connectionId,
                    ConnectionState.CONNECTED,
                    null,
                    state,
                    null,
                    null,
                    coaching.getId(),
                    false
            );
        }

        var request = coachingRequestRepository
                .findByConnection_IdAndStatus(
                        connectionId,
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
                    connectionId,
                    ConnectionState.CONNECTED,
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
                connectionId,
                ConnectionState.CONNECTED,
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
            ConnectionState state,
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

    private User findUser(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.player.connection.playerNotFound"
                ));
    }
}
