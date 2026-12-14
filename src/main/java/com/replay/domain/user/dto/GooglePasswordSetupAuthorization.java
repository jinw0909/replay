package com.replay.domain.user.dto;

import java.time.Instant;
import java.time.LocalDateTime;

public record GooglePasswordSetupAuthorization(

        Long userId,
        LocalDateTime userUpdatedAt,
        Instant expiresAt

) {

    public boolean isExpired() {
        return !expiresAt.isAfter(Instant.now());
    }
}
