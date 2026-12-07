package com.replay.domain.video.dto;

public record VideoBulkSharingResponse(
        int videoCount,
        int skippedPublicCount,
        int addedGrantCount
) {
}