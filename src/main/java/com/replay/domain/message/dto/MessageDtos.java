package com.replay.domain.message.dto;

import com.replay.domain.message.entity.Message;
import com.replay.domain.message.entity.MessageType;
import com.replay.domain.message.entity.ConversationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import com.replay.domain.connection.dto.ConnectionDtos.PlayerSummary;

import java.time.LocalDateTime;
import java.util.List;

public final class MessageDtos {

    private MessageDtos() {
    }

    public record SendRequest(

            @NotBlank
            @Size(max = Message.MAX_CONTENT_LENGTH)
            String content

    ) {
    }

    public record MessageResponse(
            Long messageId,
            Long conversationId,
            Long senderId,
            MessageType type,
            String content,
            VideoAttachmentResponse video,
            LocalDateTime createdAt,
            boolean mine
    ) {
    }

    public record ConversationResponse(
            Long conversationId,
            ConversationType type,
            Long connectionId,
            PlayerSummary player,
            boolean canSend,
            long unreadCount,
            LocalDateTime lastMessageAt,
            MessageResponse lastMessage
    ) {
    }

    public record MessagePageResponse(
            List<MessageResponse> messages,
            Long nextBeforeId,
            boolean hasMore
    ) {
    }

    public record MarkReadRequest(
            @NotNull @Positive Long messageId
    ) {
    }

    public record UnreadCountResponse(long count) {
    }

    public record SendVideoRequest(
            @NotNull @Positive Long videoId
    ) {
    }

    public record VideoAttachmentResponse(
            Long videoId,
            boolean available,
            Long durationMs,
            String thumbnailUrl,
            LocalDateTime capturedAt
    ) {
    }

    public record VideoPlaybackResponse(
            String url
    ) {
    }
}
