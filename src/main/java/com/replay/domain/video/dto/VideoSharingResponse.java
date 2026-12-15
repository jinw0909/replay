package com.replay.domain.video.dto;


import java.util.List;

public record VideoSharingResponse(
        List<Long> recipientIds
) {
}
