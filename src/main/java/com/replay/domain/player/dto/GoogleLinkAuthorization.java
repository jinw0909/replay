package com.replay.domain.player.dto;

import java.time.Instant;
import java.time.LocalDateTime;

public record GoogleLinkAuthorization(

        Long playerId,
        LocalDateTime userUpdatedAt,
        Instant expiresAt

) {
}