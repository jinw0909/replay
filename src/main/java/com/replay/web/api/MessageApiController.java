package com.replay.web.api;

import com.replay.domain.message.dto.MessageDtos.*;
import com.replay.domain.message.service.MessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/conversations")
public class MessageApiController {

    private final MessageService messageService;

    @PostMapping("/roster-connections/{rosterConnectionId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(
            Principal principal,
            @PathVariable("rosterConnectionId") Long rosterConnectionId,
            @Valid @RequestBody SendRequest request
    ) {

        return messageService.send(
                principal.getName(),
                rosterConnectionId,
                request
        );
    }

    @GetMapping
    public List<ConversationResponse> getConversations(
            Principal principal
    ) {

        return messageService.getConversations(
                principal.getName()
        );
    }

    @GetMapping("/roster-connections/{rosterConnectionId}")
    public ConversationResponse getByRosterConnection(
            Principal principal,
            @PathVariable("rosterConnectionId") Long rosterConnectionId
    ) {

        return messageService.getByRosterConnection(
                principal.getName(),
                rosterConnectionId
        );
    }

    @GetMapping("/{conversationId}/messages")
    public MessagePageResponse getMessages(
            Principal principal,
            @PathVariable("conversationId") Long conversationId,
            @RequestParam(
                    name = "beforeId",
                    required = false
            ) Long beforeId
    ) {

        return messageService.getMessages(
                principal.getName(),
                conversationId,
                beforeId
        );
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(
            Principal principal
    ) {

        return messageService.getUnreadCount(
                principal.getName()
        );
    }

    @PostMapping("/{conversationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(
            Principal principal,
            @PathVariable("conversationId") Long conversationId,
            @Valid @RequestBody MarkReadRequest request
    ) {

        messageService.markRead(
                principal.getName(),
                conversationId,
                request
        );
    }

    @PostMapping("/roster-connections/{rosterConnectionId}/videos")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse sendVideo(
            Principal principal,
            @PathVariable("rosterConnectionId") Long rosterConnectionId,
            @Valid @RequestBody SendVideoRequest request
    ) {

        return messageService.sendVideo(
                principal.getName(),
                rosterConnectionId,
                request
        );
    }

    @GetMapping("/{conversationId}/messages/{messageId}/video/playback")
    public VideoPlaybackResponse getVideoPlayback(
            Principal principal,
            @PathVariable("conversationId") Long conversationId,
            @PathVariable("messageId") Long messageId
    ) {

        return messageService.getVideoPlayback(
                principal.getName(),
                conversationId,
                messageId
        );
    }
}
