package com.replay.domain.lesson.dto;

import com.replay.domain.lesson.entity.InvitationType;

import java.time.LocalDateTime;

public record InvitationAcceptResponse(
        Long lessonId,
        InvitationType type,
        Long studentId,
        Long coachId,
        LocalDateTime connectedAt
) {
}
