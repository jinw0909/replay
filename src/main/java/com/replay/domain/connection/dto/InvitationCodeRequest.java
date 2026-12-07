package com.replay.domain.connection.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record InvitationCodeRequest(

        @NotBlank
        @Pattern(
                regexp = "(?i)^(?:[A-HJ-NP-Z2-9]{16}|[A-HJ-NP-Z2-9]{4}(?:-[A-HJ-NP-Z2-9]{4}){3})$"
        )
        String code

) {
}