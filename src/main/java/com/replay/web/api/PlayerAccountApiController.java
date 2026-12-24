package com.replay.web.api;

import com.replay.domain.player.dto.PlayerPasswordUpdateRequest;
import com.replay.domain.player.dto.PlayerPasswordSetupRequest;
import com.replay.global.security.GooglePasswordSetupSession;
import com.replay.global.exception.ApiException;
import com.replay.domain.player.service.PlayerAccountService;
import com.replay.global.security.AccountSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me")
public class PlayerAccountApiController {

    private final PlayerAccountService userAccountService;

    private final GooglePasswordSetupSession googlePasswordSetupSession;
    private final AccountSessionService accountSessionService;

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            Authentication authentication,
            @Valid @RequestBody PlayerPasswordUpdateRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {

        userAccountService.changePassword(
                authentication.getName(),
                request
        );

        accountSessionService.invalidateAllSessions(
                authentication,
                servletRequest,
                servletResponse
        );
    }

    @PutMapping("/password/setup")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setupPassword(
            Authentication authentication,
            @Valid @RequestBody PlayerPasswordSetupRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {

        var authorization = googlePasswordSetupSession
                .find(servletRequest)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "error.account.password.setup.expired"
                ));

        userAccountService.setupPassword(
                authentication.getName(),
                authorization,
                request
        );

        googlePasswordSetupSession.clear(servletRequest);

        accountSessionService.invalidateAllSessions(
                authentication,
                servletRequest,
                servletResponse
        );
    }

}