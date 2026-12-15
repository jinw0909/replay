package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.InvitationType;

import java.time.LocalDateTime;

public record InvitationAcceptResponse(
        Long connectionId,
        Long lessonId,
        InvitationType type,
        Long studentId,
        Long connectedUserId,
        LocalDateTime connectedAt
) {
}
