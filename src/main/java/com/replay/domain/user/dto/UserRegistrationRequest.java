package com.replay.domain.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserRegistrationRequest(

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