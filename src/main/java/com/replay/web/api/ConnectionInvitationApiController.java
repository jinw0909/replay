package com.replay.web.api;

import com.replay.domain.connection.dto.*;
import com.replay.domain.connection.service.ConnectionInvitationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/connections/invitations")
public class ConnectionInvitationApiController {

    private final ConnectionInvitationService
            connectionInvitationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvitationCreateResponse createInvitation(

            Principal principal,

            @Valid
            @RequestBody InvitationCreateRequest request

    ) {

        return connectionInvitationService.createInvitation(
                principal.getName(),
                request
        );
    }

    @PostMapping("/preview")
    public InvitationPreviewResponse previewInvitation(
            Principal principal,
            @Valid @RequestBody InvitationCodeRequest request
    ) {

        return connectionInvitationService.previewInvitation(
                principal.getName(),
                request
        );
    }

    @PostMapping("/accept")
    public InvitationAcceptResponse acceptInvitation(
            Principal principal,
            @Valid @RequestBody InvitationCodeRequest request
    ) {

        return connectionInvitationService.acceptInvitation(
                principal.getName(),
                request
        );
    }

    @GetMapping
    public List<InvitationSummaryResponse> getInvitations(
            Principal principal
    ) {

        return connectionInvitationService.getInvitations(
                principal.getName()
        );
    }

    @DeleteMapping("/{invitationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeInvitation(
            Principal principal,
            @PathVariable("invitationId") Long invitationId
    ) {

        connectionInvitationService.revokeInvitation(
                principal.getName(),
                invitationId
        );
    }

}