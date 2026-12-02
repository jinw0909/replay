package com.replay.domain.video.dto;

import org.springframework.data.domain.Page;

import java.util.List;

public record VideoPageResponse(
        List<VideoSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext
) {

    public static VideoPageResponse from(
            Page<VideoSummaryResponse> result
    ) {
        return new VideoPageResponse(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext()
        );
    }
}