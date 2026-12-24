package com.replay.domain.lesson.entity;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "lesson",
        indexes = {
                @Index(
                        name = "idx_lesson_student_status",
                        columnList = "student_id, status"
                ),
                @Index(
                        name = "idx_lesson_coach_status",
                        columnList = "coach_id, status"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Player student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coach_id", nullable = false)
    private Player coach;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LessonStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Lesson(Player student, Player coach) {

        if (student.getId().equals(coach.getId())) {
            throw new IllegalArgumentException(
                    "Cannot create a lesson with yourself"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        this.student = student;
        this.coach = coach;
        this.status = LessonStatus.ACTIVE;
        this.startedAt = now;
        this.createdAt = now;
    }

    public boolean isActive() {
        return status == LessonStatus.ACTIVE;
    }

    public void end() {

        if (!isActive()) {
            return;
        }

        this.status = LessonStatus.ENDED;
        this.endedAt = LocalDateTime.now();
    }
}
