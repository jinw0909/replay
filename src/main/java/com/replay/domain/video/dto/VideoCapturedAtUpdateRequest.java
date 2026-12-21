package com.replay.domain.video.dto;

import java.time.LocalDateTime;

public record VideoCapturedAtUpdateRequest(
        LocalDateTime capturedAt
) {}
