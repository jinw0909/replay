package com.replay.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.CookieClearingLogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccountSessionService {

    private final SessionRegistry sessionRegistry;

    public void invalidateAllSessions(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        Object principal = authentication.getPrincipal();

        if (principal != null) {

            sessionRegistry.getAllSessions(
                    principal,
                    false
            ).forEach(SessionInformation::expireNow);
        }

        new SecurityContextLogoutHandler().logout(
                request,
                response,
                authentication
        );

        new CookieClearingLogoutHandler(
                "JSESSIONID",
                "remember-me"
        ).logout(
                request,
                response,
                authentication
        );
    }
}