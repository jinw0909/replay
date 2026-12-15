package com.replay.web.api;

import com.replay.domain.lesson.dto.LessonsResponse;
import com.replay.domain.lesson.service.LessonService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/lessons")
public class LessonApiController {

    private final LessonService lessonService;

    @GetMapping
    public LessonsResponse getLessons(
            Principal principal
    ) {

        return lessonService.getLessons(
                principal.getName()
        );
    }

    @PostMapping("/{lessonId}/end")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void endLesson(
            Principal principal,
            @PathVariable("lessonId") Long lessonId
    ) {

        lessonService.endLesson(
                principal.getName(),
                lessonId
        );
    }
}
