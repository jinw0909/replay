package com.replay.domain.message.entity;

import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "conversation_read_state",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_conversation_read_user",
                        columnNames = {"conversation_id", "user_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_conversation_read_user",
                        columnList = "user_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConversationReadState {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conversation_id", nullable = false)
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false)
    private Long lastReadMessageId;

    @Column(nullable = false)
    private LocalDateTime readAt;

    public ConversationReadState(
            Conversation conversation,
            User user,
            Long messageId
    ) {

        this.conversation = conversation;
        this.user = user;
        this.lastReadMessageId = messageId;
        this.readAt = LocalDateTime.now();
    }

    public void advanceTo(Long messageId) {

        if (messageId <= lastReadMessageId) return;

        this.lastReadMessageId = messageId;
        this.readAt = LocalDateTime.now();
    }
}
