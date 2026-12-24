package com.replay.domain.lesson.repository;

import com.replay.domain.lesson.entity.Lesson;
import com.replay.domain.lesson.entity.LessonStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LessonRepository
        extends JpaRepository<Lesson, Long> {

    boolean existsByStudent_IdAndStatus(
            Long studentId,
            LessonStatus status
    );

    @EntityGraph(attributePaths = {"coach"})
    Optional<Lesson> findByStudent_IdAndStatus(
            Long studentId,
            LessonStatus status
    );

    @EntityGraph(attributePaths = {"coach"})
    List<Lesson> findAllByStudent_IdOrderByStartedAtDesc(
            Long studentId
    );

    @EntityGraph(attributePaths = {"student"})
    List<Lesson> findAllByCoach_IdOrderByStartedAtDesc(
            Long coachId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT l
            FROM Lesson l
            WHERE l.id = :id
            """)
    Optional<Lesson> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT
                l.student.id AS studentId,
                l.coach.id AS coachId
            FROM Lesson l
            WHERE l.id = :id
              AND (
                  l.student.id = :playerId
                  OR l.coach.id = :playerId
              )
            """)
    Optional<LessonParticipantIds> findParticipantIds(
            @Param("id") Long id,
            @Param("playerId") Long playerId
    );

    interface LessonParticipantIds {

        Long getStudentId();

        Long getCoachId();
    }
}
