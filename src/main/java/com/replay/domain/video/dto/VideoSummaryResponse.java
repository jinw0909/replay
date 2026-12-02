package com.replay.domain.video.dto;

import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoCategory;
import com.replay.domain.video.entity.VideoVisibility;

import java.time.LocalDateTime;

public record VideoSummaryResponse(
        Long id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        Long durationMs,
        VideoCategory category,
        VideoVisibility visibility,
        boolean favorite,
        LocalDateTime capturedAt,
        LocalDateTime createdAt,
        String thumbnailUrl,

        String memo
) {

    public static VideoSummaryResponse from(Video video, String thumbnailUrl) {
        return new VideoSummaryResponse(
                video.getId(),
                video.getOriginalFilename(),
                video.getContentType(),
                video.getSizeBytes(),
                video.getDurationMs(),
                video.getCategory(),
                video.getVisibility(),
                video.isFavorite(),
                video.getCapturedAt(),
                video.getCreatedAt(),
                thumbnailUrl,
                video.getMemo()
        );
    }
}