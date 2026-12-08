package com.replay.web.api;

import com.replay.domain.user.dto.UserPasswordUpdateRequest;
import com.replay.domain.user.service.UserAccountService;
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
public class UserAccountApiController {

    private final UserAccountService userAccountService;
    private final AccountSessionService accountSessionService;

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            Authentication authentication,
            @Valid @RequestBody UserPasswordUpdateRequest request,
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
}