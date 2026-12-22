package com.replay.web.api;

import com.replay.domain.connection.dto.ConnectionDtos.*;
import com.replay.domain.connection.service.ConnectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/connections")
public class ConnectionApiController {

    private final ConnectionService connectionService;

    @GetMapping
    public List<ConnectionResponse> getConnections(
            Principal principal
    ) {
        return connectionService.getConnections(
                principal.getName()
        );
    }

    @PostMapping("/requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RequestResponse request(
            Principal principal,
            @Valid @RequestBody CreateRequest request
    ) {
        return connectionService.request(
                principal.getName(),
                request
        );
    }

    @GetMapping("/requests/received")
    public List<RequestResponse> getReceived(
            Principal principal
    ) {
        return connectionService.getReceived(
                principal.getName()
        );
    }

    @GetMapping("/requests/sent")
    public List<RequestResponse> getSent(
            Principal principal
    ) {
        return connectionService.getSent(
                principal.getName()
        );
    }

    @GetMapping("/requests/pending-count")
    public CountResponse getPendingCount(
            Principal principal
    ) {
        return connectionService.getPendingCount(
                principal.getName()
        );
    }

    @PostMapping("/requests/{requestId}/accept")
    public RequestResponse accept(
            Principal principal,
            @PathVariable("requestId") Long requestId
    ) {
        return connectionService.accept(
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
        connectionService.reject(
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
        connectionService.cancel(
                principal.getName(),
                requestId
        );
    }

    @DeleteMapping("/{connectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(
            Principal principal,
            @PathVariable("connectionId") Long connectionId
    ) {
        connectionService.end(
                principal.getName(),
                connectionId
        );
    }
}
