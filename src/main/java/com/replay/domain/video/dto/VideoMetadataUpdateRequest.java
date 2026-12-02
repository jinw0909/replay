package com.replay.domain.video.dto;

import com.replay.domain.video.entity.VideoCategory;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record VideoMetadataUpdateRequest (

        VideoCategory category,

        @NotNull
        Boolean favorite,

        @Size(max = 2000)
        String memo,

        LocalDateTime capturedAt
) {}
