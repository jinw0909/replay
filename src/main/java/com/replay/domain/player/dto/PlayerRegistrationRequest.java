package com.replay.domain.player.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlayerRegistrationRequest(

        @NotBlank
        @Size(max = 50)
        String username,

        @NotBlank
        @Size(max = 255)
        String password,

        @NotBlank
        @Size(max = 255)
        String confirmPassword,

        @NotBlank
        @Size(max = 50)
        String nickname

) {
}