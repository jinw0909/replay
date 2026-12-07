package com.replay.domain.video.dto;

import com.replay.domain.video.entity.VideoVisibility;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.List;

public record VideoSharingUpdateRequest(

        @NotNull
        VideoVisibility visibility,

        @NotNull
        List<@NotNull @Positive Long> connectionIds

) {
}