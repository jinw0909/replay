package com.replay.domain.message.entity;

import com.replay.domain.connection.entity.Connection;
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
                        columnNames = "connection_id"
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
            name = "connection_id",
            nullable = true,
            updatable = false
    )
    private Connection connection;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastMessageAt;

    public Conversation(Connection connection) {

        if (!connection.isActive()) {
            throw new IllegalArgumentException(
                    "Connection is not active"
            );
        }

        this.type = ConversationType.DIRECT;
        this.connection = connection;
        this.createdAt = LocalDateTime.now();
    }

    public boolean includes(Long userId) {
        return type == ConversationType.DIRECT
                && connection != null
                && connection.includes(userId);
    }

    public boolean canSend(Long userId) {
        return includes(userId)
                && connection.isActive();
    }

    public void recordMessage(LocalDateTime sentAt) {
        this.lastMessageAt = sentAt;
    }
}
