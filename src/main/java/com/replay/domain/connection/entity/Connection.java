package com.replay.domain.connection.entity;

import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity(name = "PlayerConnection")
@Table(
        name = "player_connection",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_player_connection_pair",
                        columnNames = {"user_low_id", "user_high_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_connection_low_active",
                        columnList = "user_low_id, ended_at"
                ),
                @Index(
                        name = "idx_connection_high_active",
                        columnList = "user_high_id, ended_at"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Connection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_low_id", nullable = false)
    private User userLow;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_high_id", nullable = false)
    private User userHigh;

    @Column(nullable = false)
    private LocalDateTime connectedAt;

    private LocalDateTime endedAt;

    public Connection(User first, User second) {

        if (first.getId().equals(second.getId())) {
            throw new IllegalArgumentException(
                    "Cannot connect to yourself"
            );
        }

        if (first.getId() < second.getId()) {
            this.userLow = first;
            this.userHigh = second;
        } else {
            this.userLow = second;
            this.userHigh = first;
        }

        this.connectedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return endedAt == null;
    }

    public boolean includes(Long userId) {
        return userLow.getId().equals(userId)
                || userHigh.getId().equals(userId);
    }

    public User getOtherUser(Long userId) {

        if (userLow.getId().equals(userId)) {
            return userHigh;
        }

        if (userHigh.getId().equals(userId)) {
            return userLow;
        }

        throw new IllegalArgumentException(
                "User is not connected"
        );
    }

    public void end() {

        if (!isActive()) return;

        this.endedAt = LocalDateTime.now();
    }

    public void reactivate() {

        if (isActive()) {
            throw new IllegalStateException(
                    "Connection is already active"
            );
        }

        this.connectedAt = LocalDateTime.now();
        this.endedAt = null;
    }
}
