package com.replay.domain.lesson.dto;

import com.replay.domain.lesson.entity.LessonStatus;

import java.time.LocalDateTime;

public record LessonSummaryResponse(
        Long lessonId,
        Long playerId,
        String username,
        String nickname,
        LessonStatus status,
        LocalDateTime startedAt,
        LocalDateTime endedAt,
        String profileImageUrl
) {
}
