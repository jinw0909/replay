package com.replay.domain.roster.entity;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity(name = "RosterConnection")
@Table(
        name = "roster_connection",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_roster_connection_pair",
                        columnNames = {"player_low_id", "player_high_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_roster_connection_low_active",
                        columnList = "player_low_id, ended_at"
                ),
                @Index(
                        name = "idx_roster_connection_high_active",
                        columnList = "player_high_id, ended_at"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RosterConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_low_id", nullable = false)
    private Player playerLow;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_high_id", nullable = false)
    private Player playerHigh;

    @Column(nullable = false)
    private LocalDateTime connectedAt;

    private LocalDateTime endedAt;

    public RosterConnection(Player first, Player second) {

        if (first.getId().equals(second.getId())) {
            throw new IllegalArgumentException(
                    "Cannot connect to yourself"
            );
        }

        if (first.getId() < second.getId()) {
            this.playerLow = first;
            this.playerHigh = second;
        } else {
            this.playerLow = second;
            this.playerHigh = first;
        }

        this.connectedAt = LocalDateTime.now();
    }

    public boolean isActive() {
        return endedAt == null;
    }

    public boolean includes(Long playerId) {
        return playerLow.getId().equals(playerId)
                || playerHigh.getId().equals(playerId);
    }

    public Player getOtherPlayer(Long playerId) {

        if (playerLow.getId().equals(playerId)) {
            return playerHigh;
        }

        if (playerHigh.getId().equals(playerId)) {
            return playerLow;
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
                    "RosterConnection is already active"
            );
        }

        this.connectedAt = LocalDateTime.now();
        this.endedAt = null;
    }
}
