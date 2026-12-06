package com.replay.web.api;

import com.replay.domain.connection.dto.ConnectionsResponse;
import com.replay.domain.connection.service.UserConnectionService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/connections")
public class UserConnectionApiController {

    private final UserConnectionService userConnectionService;

    @GetMapping
    public ConnectionsResponse getConnections(
            Principal principal
    ) {

        return userConnectionService.getConnections(
                principal.getName()
        );
    }

    @DeleteMapping("/{connectionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(
            Principal principal,
            @PathVariable("connectionId") Long connectionId
    ) {

        userConnectionService.disconnect(
                principal.getName(),
                connectionId
        );
    }
}