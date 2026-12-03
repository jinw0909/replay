package com.replay.domain.video.dto;

public record VideoNavigationResponse(
        Long previousId,
        Long nextId
) {
}
