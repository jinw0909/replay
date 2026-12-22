package com.replay.domain.connection.entity;

import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "player_connection_request",
        indexes = {
                @Index(
                        name = "idx_conn_request_recipient_status",
                        columnList = "recipient_id, status"
                ),
                @Index(
                        name = "idx_conn_request_sender_status",
                        columnList = "sender_id, status"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConnectionRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connection_id")
    private Connection connection;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ConnectionRequestStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt;

    public ConnectionRequest(User sender, User recipient) {

        if (sender.getId().equals(recipient.getId())) {
            throw new IllegalArgumentException(
                    "Cannot request connection to yourself"
            );
        }

        this.sender = sender;
        this.recipient = recipient;
        this.status = ConnectionRequestStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public boolean isPending() {
        return status == ConnectionRequestStatus.PENDING;
    }

    public void accept(Connection connection) {

        ensurePending();

        if (!connection.isActive()
                || !connection.includes(sender.getId())
                || !connection.includes(recipient.getId())) {
            throw new IllegalArgumentException(
                    "Invalid connection"
            );
        }

        this.connection = connection;
        this.status = ConnectionRequestStatus.ACCEPTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void reject() {

        ensurePending();

        this.status = ConnectionRequestStatus.REJECTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void cancel() {

        ensurePending();

        this.status = ConnectionRequestStatus.CANCELED;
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
