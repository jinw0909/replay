package com.replay.domain.player.dto;

public record PlayerSearchResponse(
        Long playerId,
        String username,
        String nickname,
        String profileImageUrl
) {
}
