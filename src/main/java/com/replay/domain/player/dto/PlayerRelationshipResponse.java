package com.replay.domain.player.dto;

import com.replay.domain.coaching.entity.CoachingRequestType;

public record PlayerRelationshipResponse(
        Long playerId,
        boolean self,

        Long connectionId,
        ConnectionState connectionState,
        Long connectionRequestId,

        CoachingState coachingState,
        Long coachingRequestId,
        CoachingRequestType coachingRequestType,
        Long coachingRelationshipId,

        boolean canInviteCoach
) {

    public enum ConnectionState {
        NONE,
        SENT,
        RECEIVED,
        CONNECTED
    }

    public enum CoachingState {
        NONE,
        SENT,
        RECEIVED,
        COACH,
        STUDENT
    }
}
