package com.replay.domain.user.dto;

public record GoogleAccountStatusResponse(
        boolean linked,
        String email
) {
}
