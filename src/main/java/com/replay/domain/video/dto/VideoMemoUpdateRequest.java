package com.replay.domain.video.dto;

import jakarta.validation.constraints.Size;

public record VideoMemoUpdateRequest(
        @Size(max = 2000)
        String memo
) {}
