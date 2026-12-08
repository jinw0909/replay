package com.replay.domain.user.dto;

import java.time.Instant;
import java.time.LocalDateTime;

public record GoogleLinkAuthorization(

        Long userId,
        LocalDateTime userUpdatedAt,
        Instant expiresAt

) {
}