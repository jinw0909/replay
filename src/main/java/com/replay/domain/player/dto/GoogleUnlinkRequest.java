package com.replay.domain.player.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GoogleUnlinkRequest(

        @NotBlank
        @Size(max = 255)
        String currentPassword

) {
}