package com.replay.domain.player.dto;

import java.time.Instant;
import java.time.LocalDateTime;

public record GooglePasswordSetupAuthorization(

        Long playerId,
        LocalDateTime userUpdatedAt,
        Instant expiresAt

) {

    public boolean isExpired() {
        return !expiresAt.isAfter(Instant.now());
    }
}
