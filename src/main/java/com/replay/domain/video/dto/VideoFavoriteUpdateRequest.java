package com.replay.domain.video.dto;

import jakarta.validation.constraints.NotNull;

public record VideoFavoriteUpdateRequest (
        @NotNull
        Boolean favorite
) {}
