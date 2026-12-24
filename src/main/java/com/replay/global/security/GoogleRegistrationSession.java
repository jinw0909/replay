package com.replay.global.security;

import com.replay.domain.player.dto.GoogleRegistrationAuthorization;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
public class GoogleRegistrationSession {

    static final String SESSION_ATTRIBUTE =
            "replay_google_registration";

    private static final Duration VALIDITY =
            Duration.ofMinutes(5);

    public void save(
            HttpServletRequest request,
            String subject,
            String email,
            boolean rememberMe
    ) {

        request.getSession(true).setAttribute(
                SESSION_ATTRIBUTE,
                new GoogleRegistrationAuthorization(
                        subject,
                        email,
                        rememberMe,
                        Instant.now().plus(VALIDITY)
                )
        );
    }

    public Optional<GoogleRegistrationAuthorization> find(
            HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return Optional.empty();
        }

        Object value = session.getAttribute(SESSION_ATTRIBUTE);

        if (!(value instanceof
                GoogleRegistrationAuthorization authorization)) {
            return Optional.empty();
        }

        if (authorization.isExpired()) {
            clear(request);
            return Optional.empty();
        }

        return Optional.of(authorization);
    }

    public void clear(HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.removeAttribute(SESSION_ATTRIBUTE);
        }
    }
}
