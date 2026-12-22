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
import com.replay.domain.connection.entity.Connection;
import com.replay.domain.connection.repository.ConnectionRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.domain.connection.dto.ConnectionDtos.PlayerSummary;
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
    private final ConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final S3Service s3Service;
    private final VideoRepository videoRepository;

    private static final int PAGE_SIZE = 30;

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MessageResponse send(
            String username,
            Long connectionId,
            SendRequest request
    ) {

        SendContext context = prepareSend(
                username,
                connectionId
        );

        Conversation conversation =
                getOrCreateConversation(context.connection());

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
            Long connectionId,
            SendVideoRequest request
    ) {

        SendContext context = prepareSend(
                username,
                connectionId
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
                getOrCreateConversation(context.connection());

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
            Long connectionId
    ) {

        Long userId = getUserId(username);

        Connection connection =
                lockConnection(connectionId, userId);

        if (!connection.isActive()) {
            throw error(
                    HttpStatus.CONFLICT,
                    "inactiveConnection"
            );
        }

        User recipient = connection.getOtherUser(userId);

        User sender = connection.getOtherUser(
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

        return new SendContext(connection, sender);
    }

    private Conversation getOrCreateConversation(
            Connection connection
    ) {

        return conversationRepository
                .findByConnection_Id(connection.getId())
                .orElseGet(() ->
                        conversationRepository.save(
                                new Conversation(connection)
                        )
                );
    }

    private record SendContext(
            Connection connection,
            User sender
    ) {
    }

    public List<ConversationResponse> getConversations(
            String username
    ) {

        Long userId = getEnabledUserId(username);

        return conversationRepository
                .findAllByParticipant(userId)
                .stream()
                .map(conversation -> toConversationResponse(
                        conversation.getConnection(),
                        conversation,
                        userId
                ))
                .toList();
    }

    public ConversationResponse getByConnection(
            String username,
            Long connectionId
    ) {

        Long userId = getEnabledUserId(username);

        Connection connection = connectionRepository
                .findById(connectionId)
                .filter(item -> item.includes(userId))
                .orElseThrow(this::connectionNotFound);

        Conversation conversation = conversationRepository
                .findByConnection_Id(connectionId)
                .orElse(null);

        return toConversationResponse(
                connection,
                conversation,
                userId
        );
    }

    public MessagePageResponse getMessages(
            String username,
            Long conversationId,
            Long beforeId
    ) {

        Long userId = getEnabledUserId(username);

        conversationRepository
                .findByIdAndParticipant(conversationId, userId)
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
                .map(message -> toMessageResponse(message, userId))
                .toList();

        return new MessagePageResponse(
                responses,
                nextBeforeId,
                hasMore
        );
    }

    private ConversationResponse toConversationResponse(
            Connection connection,
            Conversation conversation,
            Long userId
    ) {

        User other = connection.getOtherUser(userId);

        String imageKey = userProfileRepository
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
                            toMessageResponse(message, userId)
                    )
                    .orElse(null);

        return new ConversationResponse(
                conversation == null
                        ? null
                        : conversation.getId(),
                ConversationType.DIRECT,
                connection.getId(),
                player,
                connection.isActive() && other.isEnabled(),
                conversation == null
                        ? 0L
                        : messageRepository.countUnreadInConversation(
                                conversation.getId(),
                                userId
                        ),
                conversation == null
                        ? null
                        : conversation.getLastMessageAt(),
                lastMessage
        );
    }

    private Long getEnabledUserId(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .map(User::getId)
                .orElseThrow(this::userNotFound);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void markRead(
            String username,
            Long conversationId,
            MarkReadRequest request
    ) {

        Long userId = getUserId(username);

        User user = lockUser(userId);

        if (!user.isEnabled()) {
            throw userNotFound();
        }

        Conversation conversation = conversationRepository
                .findByIdAndParticipant(conversationId, userId)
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
                .findByConversation_IdAndUser_Id(
                        conversationId,
                        userId
                )
                .orElseGet(() ->
                        readStateRepository.save(
                                new ConversationReadState(
                                        conversation,
                                        user,
                                        request.messageId()
                                )
                        )
                );

        state.advanceTo(request.messageId());
    }

    public UnreadCountResponse getUnreadCount(String username) {

        Long userId = getEnabledUserId(username);

        return new UnreadCountResponse(
                messageRepository.countUnreadByUserId(userId)
        );
    }

    private Connection lockConnection(
            Long connectionId,
            Long userId
    ) {

        var participants = connectionRepository
                .findParticipantIds(connectionId, userId)
                .orElseThrow(this::connectionNotFound);

        Long firstId = participants.getFirstId();
        Long secondId = participants.getSecondId();

        lockUser(Math.min(firstId, secondId));
        lockUser(Math.max(firstId, secondId));

        return connectionRepository
                .findByIdForUpdate(connectionId)
                .filter(connection -> connection.includes(userId))
                .orElseThrow(this::connectionNotFound);
    }

    private User lockUser(Long userId) {

        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(this::userNotFound);
    }

    private Long getUserId(String username) {

        return userRepository.findIdByUsername(username)
                .orElseThrow(this::userNotFound);
    }

    private MessageResponse toMessageResponse(
            Message message,
            Long userId
    ) {

        return new MessageResponse(
                message.getId(),
                message.getConversation().getId(),
                message.getSender().getId(),
                message.getType(),
                message.getContent(),
                toVideoAttachment(message),
                message.getCreatedAt(),
                message.getSender().getId().equals(userId)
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

        Long userId = getEnabledUserId(username);

        conversationRepository
                .findByIdAndParticipant(conversationId, userId)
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
