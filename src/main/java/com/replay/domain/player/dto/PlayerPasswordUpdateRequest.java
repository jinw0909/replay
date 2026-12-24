package com.replay.domain.player.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlayerPasswordUpdateRequest(

        @NotBlank
        @Size(max = 255)
        String currentPassword,

        @NotBlank
        @Size(max = 255)
        String newPassword,

        @NotBlank
        @Size(max = 255)
        String confirmPassword

) {
}