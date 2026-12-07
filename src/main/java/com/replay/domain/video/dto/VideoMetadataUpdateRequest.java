package com.replay.domain.video.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public record VideoMetadataUpdateRequest (

        @NotNull
        List<@NotNull @Positive Long> categoryIds,
        @Size(max = 2000)
        String memo,

        LocalDateTime capturedAt,

        @Size(max = 100)
        String title
) {}
