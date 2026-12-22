package com.replay.domain.coaching.entity;

import com.replay.domain.connection.entity.Connection;
import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "coaching_relationship",
        indexes = {
                @Index(
                        name = "idx_coaching_student_active",
                        columnList = "student_id, ended_at"
                ),
                @Index(
                        name = "idx_coaching_coach_active",
                        columnList = "coach_id, ended_at"
                ),
                @Index(
                        name = "idx_coaching_connection_active",
                        columnList = "connection_id, ended_at"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CoachingRelationship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false)
    private Connection connection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coach_id", nullable = false)
    private User coach;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Column(nullable = false, updatable = false)
    private LocalDateTime startedAt;

    private LocalDateTime endedAt;

    public CoachingRelationship(
            Connection connection,
            User coach,
            User student
    ) {

        if (!connection.isActive()
                || !connection.includes(coach.getId())
                || !connection.includes(student.getId())
                || coach.getId().equals(student.getId())) {

            throw new IllegalArgumentException(
                    "Invalid coaching relationship"
            );
        }

        this.connection = connection;
        this.coach = coach;
        this.student = student;
        this.startedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return endedAt == null;
    }

    public void end() {

        if (!isActive()) return;

        this.endedAt = LocalDateTime.now();
    }
}
