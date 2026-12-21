package com.replay.domain.video.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record VideoCategoryUpdateRequest(
        @NotNull
        List<@NotNull @Positive Long> categoryIds
) {}
