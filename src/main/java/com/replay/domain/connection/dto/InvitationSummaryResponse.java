package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.InvitationStatus;
import com.replay.domain.connection.entity.InvitationType;

import java.time.Instant;

public record InvitationSummaryResponse(

        Long invitationId,

        InvitationType type,

        InvitationStatus status,

        Instant createdAt,

        Instant expiresAt,

        Long usedById,

        String usedByUsername,

        String usedByNickname,

        Instant usedAt,

        Instant revokedAt

) {
}