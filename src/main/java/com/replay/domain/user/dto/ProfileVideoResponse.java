package com.replay.domain.user.dto;

import com.replay.domain.user.entity.ProfileVideo;
import com.replay.domain.user.entity.ProfileVideoCategory;
import com.replay.domain.video.entity.Video;

import java.time.LocalDateTime;

public record ProfileVideoResponse(

        Long videoId,
        ProfileVideoCategory category,
        boolean representative,
        int displayOrder,
        Long durationMs,
        String thumbnailUrl,
        LocalDateTime capturedAt,
        LocalDateTime registeredAt,
        String memo

) {

    public static ProfileVideoResponse from(
            ProfileVideo profileVideo,
            String thumbnailUrl,
            boolean includeMemo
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
                profileVideo.getCreatedAt(),
                includeMemo ? video.getMemo() : null
        );
    }
}
