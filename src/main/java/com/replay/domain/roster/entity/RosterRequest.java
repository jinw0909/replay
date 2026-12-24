package com.replay.domain.roster.entity;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "roster_request",
        indexes = {
                @Index(
                        name = "idx_roster_request_recipient_status",
                        columnList = "recipient_id, status"
                ),
                @Index(
                        name = "idx_roster_request_sender_status",
                        columnList = "sender_id, status"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RosterRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private Player sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Player recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roster_connection_id")
    private RosterConnection rosterConnection;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RosterRequestStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt;

    public RosterRequest(Player sender, Player recipient) {

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "Cannot request rosterConnection to yourself"
            );
        }

        this.sender = sender;
        this.recipient = recipient;
        this.status = RosterRequestStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public boolean isPending() {
        return status == RosterRequestStatus.PENDING;
    }

    public void accept(RosterConnection rosterConnection) {

        ensurePending();

        if (!rosterConnection.isActive()
                || !rosterConnection.includes(sender.getId())
                || !rosterConnection.includes(recipient.getId())) {
            throw new IllegalArgumentException(
                    "Invalid rosterConnection"
            );
        }

        this.rosterConnection = rosterConnection;
        this.status = RosterRequestStatus.ACCEPTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void reject() {

        ensurePending();

        this.status = RosterRequestStatus.REJECTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void cancel() {

        ensurePending();

        this.status = RosterRequestStatus.CANCELED;
        this.resolvedAt = LocalDateTime.now();
    }

    private void ensurePending() {

        if (!isPending()) {
            throw new IllegalStateException(
                    "Request is not pending"
            );
        }
    }
}
