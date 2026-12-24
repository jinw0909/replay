package com.replay.domain.message.service;

import com.replay.domain.message.dto.MessageDtos.*;
import com.replay.domain.message.entity.Conversation;
import com.replay.domain.message.entity.ConversationType;
import com.replay.domain.message.entity.Message;
import com.replay.domain.message.entity.MessageType;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import com.replay.domain.video.repository.VideoRepository;
import com.replay.domain.message.entity.ConversationReadState;
import com.replay.domain.message.repository.ConversationReadStateRepository;
import com.replay.domain.message.repository.ConversationRepository;
import com.replay.domain.message.repository.MessageRepository;
import com.replay.domain.roster.entity.RosterConnection;
import com.replay.domain.roster.repository.RosterConnectionRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.PlayerProfileRepository;
import com.replay.domain.roster.dto.RosterDtos.PlayerSummary;
import com.replay.infra.storage.s3.S3Service;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MessageService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ConversationReadStateRepository readStateRepository;
    private final RosterConnectionRepository rosterConnectionRepository;
    private final PlayerRepository playerRepository;
    private final PlayerProfileRepository playerProfileRepository;
    private final S3Service s3Service;
    private final VideoRepository videoRepository;

    private static final int PAGE_SIZE = 30;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MessageResponse send(
            String username,
            Long rosterConnectionId,
            SendRequest request
    ) {

        SendContext context = prepareSend(
                username,
                rosterConnectionId
        );

        Conversation conversation =
                getOrCreateConversation(context.rosterConnection());

        Message message = messageRepository.save(
                new Message(
                        conversation,
                        context.sender(),
                        request.content()
                )
        );

        return toMessageResponse(
                message,
                context.sender().getId()
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MessageResponse sendVideo(
            String username,
            Long rosterConnectionId,
            SendVideoRequest request
    ) {

        SendContext context = prepareSend(
                username,
                rosterConnectionId
        );

        Video video = videoRepository
                .findOwnedVideoForUpdate(
                        request.videoId(),
                        context.sender().getId()
                )
                .orElseThrow(this::videoNotFound);

        if (video.getStatus() != VideoStatus.READY) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        Conversation conversation =
                getOrCreateConversation(context.rosterConnection());

        Message message = messageRepository.save(
                Message.video(
                        conversation,
                        context.sender(),
                        video.getId()
                )
        );

        return toMessageResponse(
                message,
                context.sender().getId()
        );
    }

    private SendContext prepareSend(
            String username,
            Long rosterConnectionId
    ) {

        Long playerId = getPlayerId(username);

        RosterConnection rosterConnection =
                lockRosterConnection(rosterConnectionId, playerId);

        if (!rosterConnection.isActive()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "inactiveConnection"
            );
        }

        Player recipient = rosterConnection.getOtherPlayer(playerId);

        Player sender = rosterConnection.getOtherPlayer(
                recipient.getId()
        );

        if (!sender.isEnabled()) {
            throw userNotFound();
        }

        if (!recipient.isEnabled()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "recipientUnavailable"
            );
        }

        return new SendContext(rosterConnection, sender);
    }

    private Conversation getOrCreateConversation(
            RosterConnection rosterConnection
    ) {

        return conversationRepository
                .findByRosterConnection_Id(rosterConnection.getId())
                .orElseGet(() ->
                        conversationRepository.save(
                                new Conversation(rosterConnection)
                        )
                );
    }

    private record SendContext(
            RosterConnection rosterConnection,
            Player sender
    ) {
    }

    public List<ConversationResponse> getConversations(
            String username
    ) {

        Long playerId = getEnabledPlayerId(username);

        return conversationRepository
                .findAllByParticipant(playerId)
                .stream()
                .map(conversation -> toConversationResponse(
                        conversation.getRosterConnection(),
                        conversation,
                        playerId
                ))
                .toList();
    }

    public ConversationResponse getByRosterConnection(
            String username,
            Long rosterConnectionId
    ) {

        Long playerId = getEnabledPlayerId(username);

        RosterConnection rosterConnection = rosterConnectionRepository
                .findById(rosterConnectionId)
                .filter(item -> item.includes(playerId))
                .orElseThrow(this::connectionNotFound);

        Conversation conversation = conversationRepository
                .findByRosterConnection_Id(rosterConnectionId)
                .orElse(null);

        return toConversationResponse(
                rosterConnection,
                conversation,
                playerId
        );
    }

    public MessagePageResponse getMessages(
            String username,
            Long conversationId,
            Long beforeId
    ) {

        Long playerId = getEnabledPlayerId(username);

        conversationRepository
                .findByIdAndParticipant(conversationId, playerId)
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "conversationNotFound"
                ));

        if (beforeId != null && beforeId <= 0) {
            throw error(
                    HttpStatus.BAD_REQUEST,
                    "invalidCursor"
            );
        }

        PageRequest pageable = PageRequest.of(0, PAGE_SIZE + 1);

        List<Message> rows = beforeId == null

                ? messageRepository
                    .findByConversation_IdOrderByIdDesc(
                            conversationId,
                            pageable
                    )

                : messageRepository
                    .findByConversation_IdAndIdLessThanOrderByIdDesc(
                            conversationId,
                            beforeId,
                            pageable
                    );

        boolean hasMore = rows.size() > PAGE_SIZE;

        List<Message> page = rows.subList(
                0,
                Math.min(rows.size(), PAGE_SIZE)
        );

        Long nextBeforeId = hasMore
                ? page.getLast().getId()
                : null;

        List<MessageResponse> responses = page
                .reversed()
                .stream()
                .map(message -> toMessageResponse(message, playerId))
                .toList();

        return new MessagePageResponse(
                responses,
                nextBeforeId,
                hasMore
        );
    }

    private ConversationResponse toConversationResponse(
            RosterConnection rosterConnection,
            Conversation conversation,
            Long playerId
    ) {

        Player other = rosterConnection.getOtherPlayer(playerId);

        String imageKey = playerProfileRepository
                .findById(other.getId())
                .map(profile -> profile.getProfileImageKey())
                .orElse(null);

        PlayerSummary player = new PlayerSummary(
                other.getId(),
                other.getUsername(),
                other.getNickname(),
                s3Service.presignOptionalImage(imageKey)
        );

        MessageResponse lastMessage = conversation == null
                ? null
                : messageRepository
                    .findFirstByConversation_IdOrderByIdDesc(
                            conversation.getId()
                    )
                    .map(message ->
                            toMessageResponse(message, playerId)
                    )
                    .orElse(null);

        return new ConversationResponse(
                conversation == null
                        ? null
                        : conversation.getId(),
                ConversationType.DIRECT,
                rosterConnection.getId(),
                player,
                rosterConnection.isActive() && other.isEnabled(),
                conversation == null
                        ? 0L
                        : messageRepository.countUnreadInConversation(
                                conversation.getId(),
                                playerId
                        ),
                conversation == null
                        ? null
                        : conversation.getLastMessageAt(),
                lastMessage
        );
    }

    private Long getEnabledPlayerId(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .map(Player::getId)
                .orElseThrow(this::userNotFound);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markRead(
            String username,
            Long conversationId,
            MarkReadRequest request
    ) {

        Long playerId = getPlayerId(username);

        Player player = lockPlayer(playerId);

        if (!player.isEnabled()) {
            throw userNotFound();
        }

        Conversation conversation = conversationRepository
                .findByIdAndParticipant(conversationId, playerId)
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "conversationNotFound"
                ));

        if (!messageRepository.existsByIdAndConversation_Id(
                request.messageId(),
                conversationId
        )) {

            throw error(
                    HttpStatus.NOT_FOUND,
                    "messageNotFound"
            );
        }

        ConversationReadState state = readStateRepository
                .findByConversation_IdAndPlayer_Id(
                        conversationId,
                        playerId
                )
                .orElseGet(() ->
                        readStateRepository.save(
                                new ConversationReadState(
                                        conversation,
                                        player,
                                        request.messageId()
                                )
                        )
                );

        state.advanceTo(request.messageId());
    }

    public UnreadCountResponse getUnreadCount(String username) {

        Long playerId = getEnabledPlayerId(username);

        return new UnreadCountResponse(
                messageRepository.countUnreadByPlayerId(playerId)
        );
    }

    private RosterConnection lockRosterConnection(
            Long rosterConnectionId,
            Long playerId
    ) {

        var participants = rosterConnectionRepository
                .findParticipantIds(rosterConnectionId, playerId)
                .orElseThrow(this::connectionNotFound);

        Long firstId = participants.getFirstId();
        Long secondId = participants.getSecondId();

        lockPlayer(Math.min(firstId, secondId));
        lockPlayer(Math.max(firstId, secondId));

        return rosterConnectionRepository
                .findByIdForUpdate(rosterConnectionId)
                .filter(rosterConnection -> rosterConnection.includes(playerId))
                .orElseThrow(this::connectionNotFound);
    }

    private Player lockPlayer(Long playerId) {

        return playerRepository.findByIdForUpdate(playerId)
                .orElseThrow(this::userNotFound);
    }

    private Long getPlayerId(String username) {

        return playerRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);
    }

    private MessageResponse toMessageResponse(
            Message message,
            Long playerId
    ) {

        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getType(),
                message.getContent(),
                toVideoAttachment(message),
                message.getCreatedAt(),
                message.getSender().getId().equals(playerId)
        );
    }

    private VideoAttachmentResponse toVideoAttachment(
            Message message
    ) {

        if (message.getType() != MessageType.VIDEO) {
            return null;
        }

        Video video = findMessageVideo(message);

        if (video == null) {

            return new VideoAttachmentResponse(
                    message.getVideoId(),
                    false,
                    null,
                    null,
                    null
            );
        }

        return new VideoAttachmentResponse(
                video.getId(),
                true,
                video.getDurationMs(),
                s3Service.presignOptionalImage(
                        video.getThumbnailKey()
                ),
                video.getCapturedAt()
        );
    }

    private Video findMessageVideo(Message message) {

        if (message.getType() != MessageType.VIDEO
                || message.getVideoId() == null) {
            return null;
        }

        return videoRepository
                .findByIdAndOwner_Id(
                        message.getVideoId(),
                        message.getSender().getId()
                )
                .filter(video ->
                        video.getStatus() == VideoStatus.READY
                )
                .orElse(null);
    }

    public VideoPlaybackResponse getVideoPlayback(
            String username,
            Long conversationId,
            Long messageId
    ) {

        Long playerId = getEnabledPlayerId(username);

        conversationRepository
                .findByIdAndParticipant(conversationId, playerId)
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "conversationNotFound"
                ));

        Message message = messageRepository
                .findByIdAndConversation_Id(
                        messageId,
                        conversationId
                )
                .orElseThrow(() -> error(
                        HttpStatus.NOT_FOUND,
                        "messageNotFound"
                ));

        Video video = findMessageVideo(message);

        if (video == null) {
            throw videoNotFound();
        }

        return new VideoPlaybackResponse(
                s3Service.presignPlayback(
                        video.getStorageKey()
                )
        );
    }

    private ApiException videoNotFound() {

        return error(
                HttpStatus.NOT_FOUND,
                "videoNotFound"
        );
    }

    private ApiException error(
            HttpStatus status,
            String key
    ) {
        return new ApiException(
                status,
                "error.message." + key
        );
    }

    private ApiException userNotFound() {
        return error(
                HttpStatus.NOT_FOUND,
                "userNotFound"
        );
    }

    private ApiException connectionNotFound() {
        return error(
                HttpStatus.NOT_FOUND,
                "connectionNotFound"
        );
    }
}
