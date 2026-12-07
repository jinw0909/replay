package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.InvitationType;

import java.time.Instant;

public record InvitationPreviewResponse(

        Long invitationId,

        InvitationType type,

        Long inviterId,

        String inviterUsername,

        String inviterNickname,

        Instant expiresAt

) {
}