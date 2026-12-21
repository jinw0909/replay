package com.replay.domain.video.dto;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.video.entity.Video;

import java.time.LocalDateTime;
import java.util.List;

public record VideoSummaryResponse(

        Long id,
        String originalFilename,
        String contentType,
        long sizeBytes,
        Long durationMs,

        List<CategoryResponse> categories,

        boolean favorite,
        LocalDateTime capturedAt,
        LocalDateTime originalCapturedAt,
        LocalDateTime createdAt,
        String thumbnailUrl,
        String memo,
        boolean ownedByMe,
        Long ownerId,
        String ownerNickname

) {

    public static VideoSummaryResponse from(
            Video video,
            String thumbnailUrl,
            List<CategoryResponse> categories,
            boolean ownedByMe
    ) {

        return new VideoSummaryResponse(
                video.getId(),
                video.getOriginalFilename(),
                video.getContentType(),
                video.getSizeBytes(),
                video.getDurationMs(),

                categories,

                ownedByMe && video.isFavorite(),
                video.getCapturedAt(),
                ownedByMe ? video.getOriginalCapturedAt() : null,
                video.getCreatedAt(),
                thumbnailUrl,
                ownedByMe ? video.getMemo() : null,
                ownedByMe,
                video.getOwner().getId(),
                video.getOwner().getNickname()
        );
    }
}