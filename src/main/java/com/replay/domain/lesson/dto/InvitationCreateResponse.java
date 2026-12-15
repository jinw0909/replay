package com.replay.domain.lesson.dto;

import com.replay.domain.lesson.entity.InvitationType;

import java.time.Instant;

public record InvitationCreateResponse(

        Long invitationId,

        InvitationType type,

        String code,

        Instant createdAt,

        Instant expiresAt

) {
}
