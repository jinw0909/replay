package com.replay.web.api;

import com.replay.domain.roster.dto.RosterDtos.*;
import com.replay.domain.roster.service.RosterService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/roster")
public class RosterApiController {

    private final RosterService rosterService;

    @GetMapping
    public List<RosterConnectionResponse> getRosterConnections(
            Principal principal
    ) {
        return rosterService.getRosterConnections(
                principal.getName()
        );
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse request(
            Principal principal,
            @Valid @RequestBody CreateRequest request
    ) {
        return rosterService.request(
                principal.getName(),
                request
        );
    }

    @GetMapping("/requests/received")
    public List<RequestResponse> getReceived(
            Principal principal
    ) {
        return rosterService.getReceived(
                principal.getName()
        );
    }

    @GetMapping("/requests/sent")
    public List<RequestResponse> getSent(
            Principal principal
    ) {
        return rosterService.getSent(
                principal.getName()
        );
    }

    @GetMapping("/requests/pending-count")
    public CountResponse getPendingCount(
            Principal principal
    ) {
        return rosterService.getPendingCount(
                principal.getName()
        );
    }

    @PostMapping("/requests/{requestId}/accept")
    public RequestResponse accept(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        return rosterService.accept(
                principal.getName(),
                requestId
        );
    }

    @PostMapping("/requests/{requestId}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        rosterService.reject(
                principal.getName(),
                requestId
        );
    }

    @DeleteMapping("/requests/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        rosterService.cancel(
                principal.getName(),
                requestId
        );
    }

    @DeleteMapping("/{rosterConnectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(
            Principal principal,
            @PathVariable("rosterConnectionId") Long rosterConnectionId
    ) {
        rosterService.end(
                principal.getName(),
                rosterConnectionId
        );
    }
}
