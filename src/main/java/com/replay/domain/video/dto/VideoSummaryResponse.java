package com.replay.domain.video.dto;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoVisibility;

import java.time.LocalDateTime;
import java.util.List;

public record VideoSummaryResponse(

        Long id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        Long durationMs,

        List<CategoryResponse> categories,

        VideoVisibility visibility,
        boolean favorite,
        LocalDateTime capturedAt,
        LocalDateTime createdAt,
        String thumbnailUrl,
        String memo

) {

    public static VideoSummaryResponse from(
            Video video,
            String thumbnailUrl,
            List<CategoryResponse> categories
    ) {

        return new VideoSummaryResponse(
                video.getId(),
                video.getOriginalFilename(),
                video.getContentType(),
                video.getSizeBytes(),
                video.getDurationMs(),

                categories,

                video.getVisibility(),
                video.isFavorite(),
                video.getCapturedAt(),
                video.getCreatedAt(),
                thumbnailUrl,
                video.getMemo()
        );
    }
}