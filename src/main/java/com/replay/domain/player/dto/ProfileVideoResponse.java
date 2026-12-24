package com.replay.domain.player.dto;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.player.entity.ProfileVideo;
import com.replay.domain.player.entity.ProfileVideoCategory;
import com.replay.domain.video.entity.Video;

import java.time.LocalDateTime;
import java.util.List;

public record ProfileVideoResponse(

        Long videoId,
        ProfileVideoCategory category,
        boolean representative,
        int displayOrder,
        Long durationMs,
        String thumbnailUrl,
        LocalDateTime capturedAt,
        LocalDateTime createdAt,
        List<CategoryResponse> categories,
        LocalDateTime registeredAt,
        String memo

) {

    public static ProfileVideoResponse from(
            ProfileVideo profileVideo,
            String thumbnailUrl,
            boolean includeMemo,
            List<CategoryResponse> categories
    ) {

        Video video = profileVideo.getVideo();

        return new ProfileVideoResponse(
                video.getId(),
                profileVideo.getCategory(),
                profileVideo.isRepresentative(),
                profileVideo.getDisplayOrder(),
                video.getDurationMs(),
                thumbnailUrl,
                video.getCapturedAt(),
                video.getCreatedAt(),
                categories,
                profileVideo.getCreatedAt(),
                includeMemo ? video.getMemo() : null
        );
    }
}
