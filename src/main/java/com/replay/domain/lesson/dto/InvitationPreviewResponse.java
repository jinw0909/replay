package com.replay.domain.lesson.dto;

import com.replay.domain.lesson.entity.InvitationType;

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
