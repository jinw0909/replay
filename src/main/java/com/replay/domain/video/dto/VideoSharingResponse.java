package com.replay.domain.video.dto;

import com.replay.domain.video.entity.VideoVisibility;

import java.util.List;

public record VideoSharingResponse(
        VideoVisibility visibility,
        List<Long> connectionIds
) {
}