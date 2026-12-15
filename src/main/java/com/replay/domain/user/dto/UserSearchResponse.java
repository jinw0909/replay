package com.replay.domain.user.dto;

public record UserSearchResponse(
        Long userId,
        String username,
        String nickname,
        String profileImageUrl
) {
}
