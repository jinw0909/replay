package com.replay.domain.video.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record VideoUploadInitResponse(
        Long videoId,
        String uploadUrl,
        Map<String, List<String>> headers,
        Instant expiresAt
) {
}