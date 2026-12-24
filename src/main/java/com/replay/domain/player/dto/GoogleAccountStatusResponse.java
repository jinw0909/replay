package com.replay.domain.player.dto;

public record GoogleAccountStatusResponse(
        boolean linked,
        String email
) {
}
