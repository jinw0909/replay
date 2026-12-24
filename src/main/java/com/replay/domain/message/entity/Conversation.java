package com.replay.domain.message.entity;

import com.replay.domain.roster.entity.RosterConnection;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "conversation",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_conversation_connection",
                        columnNames = "roster_connection_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private ConversationType type;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "roster_connection_id",
            nullable = true,
            updatable = false
    )
    private RosterConnection rosterConnection;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastMessageAt;

    public Conversation(RosterConnection rosterConnection) {

        if (!rosterConnection.isActive()) {
            throw new IllegalArgumentException(
                    "RosterConnection is not active"
            );
        }

        this.type = ConversationType.DIRECT;
        this.rosterConnection = rosterConnection;
        this.createdAt = LocalDateTime.now();
    }

    public boolean includes(Long playerId) {
        return type == ConversationType.DIRECT
                && rosterConnection != null
                && rosterConnection.includes(playerId);
    }

    public boolean canSend(Long playerId) {
        return includes(playerId)
                && rosterConnection.isActive();
    }

    public void recordMessage(LocalDateTime sentAt) {
        this.lastMessageAt = sentAt;
    }
}
