package com.replay.domain.video.dto;

import jakarta.validation.constraints.Positive;

import java.time.LocalDateTime;

public record VideoUploadCompleteRequest(
        @Positive
        Long durationMs,
        LocalDateTime capturedAt
) {
}