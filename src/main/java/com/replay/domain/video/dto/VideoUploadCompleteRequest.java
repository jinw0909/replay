package com.replay.domain.video.dto;

import jakarta.validation.constraints.Positive;

public record VideoUploadCompleteRequest(
        @Positive
        Long durationMs
) {
}