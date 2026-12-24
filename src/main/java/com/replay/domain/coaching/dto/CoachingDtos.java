package com.replay.domain.coaching.dto;

import com.replay.domain.coaching.entity.CoachingRequestStatus;
import com.replay.domain.coaching.entity.CoachingRequestType;
import com.replay.domain.roster.dto.RosterDtos.PlayerSummary;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;
import java.util.List;

public final class CoachingDtos {

    private CoachingDtos() {
    }

    public record CreateRequest(
            @NotNull @Positive Long rosterConnectionId,
            @NotNull CoachingRequestType type
    ) {
    }

    public record RequestResponse(
            Long requestId,
            Long rosterConnectionId,
            Long relationshipId,
            CoachingRequestType type,
            CoachingRequestStatus status,
            PlayerSummary sender,
            PlayerSummary recipient,
            LocalDateTime createdAt,
            LocalDateTime resolvedAt
    ) {
    }

    public record RelationshipResponse(
            Long relationshipId,
            Long rosterConnectionId,
            PlayerSummary coach,
            PlayerSummary student,
            LocalDateTime startedAt
    ) {
    }

    public record MyCoachingResponse(
            RelationshipResponse learning,
            List<RelationshipResponse> teaching
    ) {
    }

    public record CountResponse(long count) {
    }
}
