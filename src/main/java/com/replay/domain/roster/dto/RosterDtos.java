package com.replay.domain.roster.dto;

import com.replay.domain.roster.entity.RosterRequestStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public final class RosterDtos {

    private RosterDtos() {
    }

    public record CreateRequest(
            @NotNull @Positive Long recipientId
    ) {
    }

    public record PlayerSummary(
            Long playerId,
            String username,
            String nickname,
            String profileImageUrl
    ) {
    }

    public record RosterConnectionResponse(
            Long rosterConnectionId,
            PlayerSummary player,
            LocalDateTime connectedAt
    ) {
    }

    public record RequestResponse(
            Long requestId,
            Long rosterConnectionId,
            PlayerSummary sender,
            PlayerSummary recipient,
            RosterRequestStatus status,
            LocalDateTime createdAt,
            LocalDateTime resolvedAt
    ) {
    }

    public record CountResponse(
            long count
    ) {
    }
}
