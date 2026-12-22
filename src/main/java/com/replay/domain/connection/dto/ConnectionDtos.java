package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.ConnectionRequestStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public final class ConnectionDtos {

    private ConnectionDtos() {
    }

    public record CreateRequest(
            @NotNull @Positive Long recipientId
    ) {
    }

    public record PlayerSummary(
            Long userId,
            String username,
            String nickname,
            String profileImageUrl
    ) {
    }

    public record ConnectionResponse(
            Long connectionId,
            PlayerSummary player,
            LocalDateTime connectedAt
    ) {
    }

    public record RequestResponse(
            Long requestId,
            Long connectionId,
            PlayerSummary sender,
            PlayerSummary recipient,
            ConnectionRequestStatus status,
            LocalDateTime createdAt,
            LocalDateTime resolvedAt
    ) {
    }

    public record CountResponse(
            long count
    ) {
    }
}
