package com.replay.domain.lesson.dto;

import com.replay.domain.lesson.entity.InvitationType;
import jakarta.validation.constraints.NotNull;

public record InvitationCreateRequest(

        @NotNull
        InvitationType type

) {
}
