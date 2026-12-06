package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.InvitationType;
import jakarta.validation.constraints.NotNull;

public record InvitationCreateRequest(

        @NotNull
        InvitationType type

) {
}