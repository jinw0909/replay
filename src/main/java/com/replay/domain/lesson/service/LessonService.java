package com.replay.domain.lesson.service;

import com.replay.domain.lesson.dto.LessonSummaryResponse;
import com.replay.domain.lesson.dto.LessonsResponse;
import com.replay.domain.lesson.entity.Lesson;
import com.replay.domain.lesson.entity.LessonStatus;
import com.replay.domain.lesson.repository.LessonRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.infra.storage.s3.S3Service;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LessonService {

    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final S3Service s3Service;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Lesson createLesson(Long studentId, Long coachId) {

        if (studentId.equals(coachId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.lesson.selfLesson"
            );
        }

        User first = lockUser(Math.min(studentId, coachId));
        User second = lockUser(Math.max(studentId, coachId));

        User student = first.getId().equals(studentId)
                ? first
                : second;

        User coach = first.getId().equals(coachId)
                ? first
                : second;

        if (lessonRepository.existsByStudent_IdAndStatus(
                studentId,
                LessonStatus.ACTIVE
        )) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.lesson.alreadyActive"
            );
        }

        return lessonRepository.save(
                new Lesson(student, coach)
        );
    }

    public LessonsResponse getLessons(String username) {

        User user = userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(this::userNotFound);

        List<Lesson> learning =
                lessonRepository
                        .findAllByStudent_IdOrderByStartedAtDesc(
                                user.getId()
                        );

        List<Lesson> teaching =
                lessonRepository
                        .findAllByCoach_IdOrderByStartedAtDesc(
                                user.getId()
                        );

        Set<Long> userIds = new HashSet<>();

        learning.forEach(lesson ->
                userIds.add(lesson.getCoach().getId())
        );

        teaching.forEach(lesson ->
                userIds.add(lesson.getStudent().getId())
        );

        Map<Long, String> profileImageUrls =
                new HashMap<>();

        if (!userIds.isEmpty()) {
            userProfileRepository.findAllById(userIds)
                    .forEach(profile -> {

                        String imageKey =
                                profile.getProfileImageKey();

                        if (imageKey != null) {
                            profileImageUrls.put(
                                    profile.getUserId(),
                                    s3Service.presignOptionalImage(imageKey)
                            );
                        }
                    });
        }

        return new LessonsResponse(
                learning.stream()
                        .map(lesson -> toResponse(
                                lesson,
                                lesson.getCoach(),
                                profileImageUrls
                        ))
                        .toList(),

                teaching.stream()
                        .map(lesson -> toResponse(
                                lesson,
                                lesson.getStudent(),
                                profileImageUrls
                        ))
                        .toList()
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void endLesson(String username, Long lessonId) {

        Long userId = userRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);

        var participants = lessonRepository
                .findParticipantIds(lessonId, userId)
                .orElseThrow(this::lessonNotFound);

        User first = userRepository.findByIdForUpdate(
                Math.min(
                        participants.getStudentId(),
                        participants.getCoachId()
                )
        ).orElseThrow(this::userNotFound);

        User second = userRepository.findByIdForUpdate(
                Math.max(
                        participants.getStudentId(),
                        participants.getCoachId()
                )
        ).orElseThrow(this::userNotFound);

        User currentUser = first.getId().equals(userId)
                ? first
                : second;

        if (!currentUser.isEnabled()) {
            throw userNotFound();
        }

        Lesson lesson = lessonRepository
                .findByIdForUpdate(lessonId)
                .orElseThrow(this::lessonNotFound);

        if (!lesson.getStudent().getId().equals(userId)
                && !lesson.getCoach().getId().equals(userId)) {
            throw lessonNotFound();
        }

        lesson.end();
    }

    private LessonSummaryResponse toResponse(
            Lesson lesson,
            User counterpart,
            Map<Long, String> profileImageUrls
    ) {

        return new LessonSummaryResponse(
                lesson.getId(),
                counterpart.getId(),
                counterpart.getUsername(),
                counterpart.getNickname(),
                lesson.getStatus(),
                lesson.getStartedAt(),
                lesson.getEndedAt(),
                profileImageUrls.get(counterpart.getId())
        );
    }

    private ApiException userNotFound() {
        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.lesson.userNotFound"
        );
    }

    private ApiException lessonNotFound() {
        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.lesson.notFound"
        );
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.lesson.userNotFound"
                ));
    }
}
