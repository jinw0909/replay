package com.replay.domain.lesson.dto;

import java.util.List;

public record LessonsResponse(
        List<LessonSummaryResponse> learning,
        List<LessonSummaryResponse> teaching
) {
}
