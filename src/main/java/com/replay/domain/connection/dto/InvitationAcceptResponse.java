package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.ConnectionType;

import java.time.LocalDateTime;

public record InvitationAcceptResponse(

        Long connectionId,

        ConnectionType type,

        Long studentId,

        Long connectedUserId,

        LocalDateTime connectedAt

) {
}