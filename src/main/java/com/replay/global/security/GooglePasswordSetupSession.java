package com.replay.global.security;

import com.replay.domain.player.dto.GooglePasswordSetupAuthorization;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GooglePasswordSetupSession {

    static final String SESSION_ATTRIBUTE =
            "replay_google_password_setup_verified";

    public void save(
            HttpServletRequest request,
            GooglePasswordSetupAuthorization authorization
    ) {
        request.getSession(true).setAttribute(
                SESSION_ATTRIBUTE,
                authorization
        );
    }

    public Optional<GooglePasswordSetupAuthorization> find(
            HttpServletRequest request
    ) {

        HttpSession session = request.getSession(false);

        if (session == null) {
            return Optional.empty();
        }

        Object value = session.getAttribute(SESSION_ATTRIBUTE);

        if (!(value instanceof
                GooglePasswordSetupAuthorization authorization)) {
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
