package com.replay.domain.player.dto;

import java.time.Instant;

public record GoogleRegistrationAuthorization(
        String subject,
        String email,
        boolean rememberMe,
        Instant expiresAt
) {

    public boolean isExpired() {
        return !expiresAt.isAfter(Instant.now());
    }
}
