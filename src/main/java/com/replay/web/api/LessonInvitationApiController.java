package com.replay.web.api;

import com.replay.domain.lesson.dto.*;
import com.replay.domain.lesson.service.LessonInvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/lessons/invitations")
public class LessonInvitationApiController {

    private final LessonInvitationService
            lessonInvitationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationCreateResponse createInvitation(

            Principal principal,

            @Valid
            @RequestBody InvitationCreateRequest request

    ) {

        return lessonInvitationService.createInvitation(
                principal.getName(),
                request
        );
    }

    @PostMapping("/preview")
    public InvitationPreviewResponse previewInvitation(
            Principal principal,
            @Valid @RequestBody InvitationCodeRequest request
    ) {

        return lessonInvitationService.previewInvitation(
                principal.getName(),
                request
        );
    }

    @PostMapping("/accept")
    public InvitationAcceptResponse acceptInvitation(
            Principal principal,
            @Valid @RequestBody InvitationCodeRequest request
    ) {

        return lessonInvitationService.acceptInvitation(
                principal.getName(),
                request
        );
    }

    @GetMapping
    public List<InvitationSummaryResponse> getInvitations(
            Principal principal
    ) {

        return lessonInvitationService.getInvitations(
                principal.getName()
        );
    }

    @DeleteMapping("/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvitation(
            Principal principal,
            @PathVariable("invitationId") Long invitationId
    ) {

        lessonInvitationService.revokeInvitation(
                principal.getName(),
                invitationId
        );
    }

}
