package com.replay.domain.connection.dto;

import com.replay.domain.connection.entity.ConnectionType;

import java.time.LocalDateTime;

public record ConnectionSummaryResponse(

        Long connectionId,

        Long userId,

        String username,

        String nickname,

        ConnectionType type,

        LocalDateTime connectedAt,

        String profileImageUrl

) {
}