package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.InvitationType;

import java.time.Instant;

public record InvitationCreateResponse(

        Long invitationId,

        InvitationType type,

        String code,

        Instant createdAt,

        Instant expiresAt

) {
}