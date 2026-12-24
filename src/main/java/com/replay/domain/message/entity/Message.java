package com.replay.domain.message.entity;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "conversation_message",
        indexes = {
                @Index(
                        name = "idx_message_conversation_cursor",
                        columnList = "conversation_id, id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Message {

    public static final int MAX_CONTENT_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "conversation_id",
            nullable = false,
            updatable = false
    )
    private Conversation conversation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "sender_id",
            nullable = false,
            updatable = false
    )
    private Player sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private MessageType type;

    @Column(name = "video_id", updatable = false)
    private Long videoId;

    @Column(nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Message(
            Conversation conversation,
            Player sender,
            String content
    ) {

        this(
                conversation,
                sender,
                MessageType.TEXT,
                content,
                null
        );
    }

    public static Message video(
            Conversation conversation,
            Player sender,
            Long videoId
    ) {

        return new Message(
                conversation,
                sender,
                MessageType.VIDEO,
                "",
                videoId
        );
    }

    private Message(
            Conversation conversation,
            Player sender,
            MessageType type,
            String content,
            Long videoId
    ) {

        if (!conversation.canSend(sender.getId())) {
            throw new IllegalArgumentException(
                    "Message sender is not allowed"
            );
        }

        if (type == MessageType.TEXT
                && (content == null
                    || content.isBlank()
                    || content.length() > MAX_CONTENT_LENGTH)) {

            throw new IllegalArgumentException(
                    "Invalid message content"
            );
        }

        if (type == MessageType.VIDEO
                && (videoId == null || videoId <= 0)) {

            throw new IllegalArgumentException(
                    "Invalid video ID"
            );
        }

        this.conversation = conversation;
        this.sender = sender;
        this.type = type;
        this.content = content.strip();
        this.videoId = videoId;
        this.createdAt = LocalDateTime.now();

        conversation.recordMessage(this.createdAt);
    }
}
