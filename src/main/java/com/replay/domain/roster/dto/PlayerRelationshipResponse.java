package com.replay.domain.roster.dto;

import com.replay.domain.coaching.entity.CoachingRequestType;

public record PlayerRelationshipResponse(
        Long playerId,
        boolean self,

        Long rosterConnectionId,
        RosterConnectionState rosterConnectionState,
        Long rosterRequestId,

        CoachingState coachingState,
        Long coachingRequestId,
        CoachingRequestType coachingRequestType,
        Long coachingRelationshipId,

        boolean canInviteCoach
) {

    public enum RosterConnectionState {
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
