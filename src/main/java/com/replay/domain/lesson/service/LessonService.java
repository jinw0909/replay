package com.replay.domain.lesson.service;

import com.replay.domain.lesson.dto.LessonSummaryResponse;
import com.replay.domain.lesson.dto.LessonsResponse;
import com.replay.domain.lesson.entity.Lesson;
import com.replay.domain.lesson.entity.LessonStatus;
import com.replay.domain.lesson.repository.LessonRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerProfileRepository;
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
    private final PlayerRepository playerRepository;
    private final PlayerProfileRepository playerProfileRepository;
    private final S3Service s3Service;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Lesson createLesson(Long studentId, Long coachId) {

        if (studentId.equals(coachId)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.lesson.selfLesson"
            );
        }

        Player first = lockPlayer(Math.min(studentId, coachId));
        Player second = lockPlayer(Math.max(studentId, coachId));

        Player student = first.getId().equals(studentId)
                ? first
                : second;

        Player coach = first.getId().equals(coachId)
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

        Player player = playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(this::userNotFound);

        List<Lesson> learning =
                lessonRepository
                        .findAllByStudent_IdOrderByStartedAtDesc(
                                player.getId()
                        );

        List<Lesson> teaching =
                lessonRepository
                        .findAllByCoach_IdOrderByStartedAtDesc(
                                player.getId()
                        );

        Set<Long> playerIds = new HashSet<>();

        learning.forEach(lesson ->
                playerIds.add(lesson.getCoach().getId())
        );

        teaching.forEach(lesson ->
                playerIds.add(lesson.getStudent().getId())
        );

        Map<Long, String> profileImageUrls =
                new HashMap<>();

        if (!playerIds.isEmpty()) {
            playerProfileRepository.findAllById(playerIds)
                    .forEach(profile -> {

                        String imageKey =
                                profile.getProfileImageKey();

                        if (imageKey != null) {
                            profileImageUrls.put(
                                    profile.getPlayerId(),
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

        Long playerId = playerRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);

        var participants = lessonRepository
                .findParticipantIds(lessonId, playerId)
                .orElseThrow(this::lessonNotFound);

        Player first = playerRepository.findByIdForUpdate(
                Math.min(
                        participants.getStudentId(),
                        participants.getCoachId()
                )
        ).orElseThrow(this::userNotFound);

        Player second = playerRepository.findByIdForUpdate(
                Math.max(
                        participants.getStudentId(),
                        participants.getCoachId()
                )
        ).orElseThrow(this::userNotFound);

        Player currentPlayer = first.getId().equals(playerId)
                ? first
                : second;

        if (!currentPlayer.isEnabled()) {
            throw userNotFound();
        }

        Lesson lesson = lessonRepository
                .findByIdForUpdate(lessonId)
                .orElseThrow(this::lessonNotFound);

        if (!lesson.getStudent().getId().equals(playerId)
                && !lesson.getCoach().getId().equals(playerId)) {
            throw lessonNotFound();
        }

        lesson.end();
    }

    private LessonSummaryResponse toResponse(
            Lesson lesson,
            Player counterpart,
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

    private Player lockPlayer(Long playerId) {

        return playerRepository.findByIdForUpdate(playerId)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.lesson.userNotFound"
                ));
    }
}
