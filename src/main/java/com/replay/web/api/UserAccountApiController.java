package com.replay.web.api;

import com.replay.domain.user.dto.UserPasswordUpdateRequest;
import com.replay.domain.user.service.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me")
public class UserAccountApiController {

    private final UserAccountService userAccountService;
    private final SessionRegistry sessionRegistry;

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

        Object principal = authentication.getPrincipal();

        if (principal != null) {

            sessionRegistry.getAllSessions(
                    principal,
                    false
            ).forEach(SessionInformation::expireNow);
        }

        new SecurityContextLogoutHandler().logout(
                servletRequest,
                servletResponse,
                authentication
        );

        new CookieClearingLogoutHandler("JSESSIONID", "remember-me")
                .logout(
                        servletRequest,
                        servletResponse,
                        authentication
                );
    }
}