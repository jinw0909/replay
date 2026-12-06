package com.replay.domain.connection.entity;

import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_connection",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_connection_pair",
                        columnNames = {
                                "student_id",
                                "connected_user_id"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_connection_student_type",
                        columnList = "student_id, type, status"
                ),
                @Index(
                        name = "idx_connection_connected_user",
                        columnList = "connected_user_id, status"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connected_user_id", nullable = false)
    private User connectedUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectionStatus status;

    @Column(nullable = false)
    private LocalDateTime connectedAt;

    private LocalDateTime disconnectedAt;

    public UserConnection(
            User student,
            User connectedUser,
            ConnectionType type
    ) {

        if (student.getId().equals(connectedUser.getId())) {
            throw new IllegalArgumentException(
                    "Cannot connect to yourself"
            );
        }

        this.student = student;
        this.connectedUser = connectedUser;
        this.type = type;
        this.status = ConnectionStatus.ACTIVE;
        this.connectedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return status == ConnectionStatus.ACTIVE;
    }

    public boolean isCoach() {
        return type == ConnectionType.COACH;
    }

    public void disconnect() {

        if (!isActive()) {
            return;
        }

        this.status = ConnectionStatus.DISCONNECTED;
        this.disconnectedAt = LocalDateTime.now();
    }

    public void reconnect(ConnectionType type) {

        if (isActive()) {
            throw new IllegalStateException(
                    "Connection is already active"
            );
        }

        this.type = type;
        this.status = ConnectionStatus.ACTIVE;
        this.connectedAt = LocalDateTime.now();
        this.disconnectedAt = null;
    }
}