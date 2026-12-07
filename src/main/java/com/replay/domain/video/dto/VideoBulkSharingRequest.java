package com.replay.domain.video.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record VideoBulkSharingRequest(

        @NotEmpty
        @Size(max = 100)
        List<@NotNull @Positive Long> videoIds,

        @NotEmpty
        @Size(max = 20)
        List<@NotNull @Positive Long> connectionIds

) {
}