package com.replay.global.security;

import lombok.Getter;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

@Getter
public class GoogleRegistrationRequiredException
        extends OAuth2AuthenticationException {

    private final String subject;
    private final String email;
    private final boolean rememberMe;

    public GoogleRegistrationRequiredException(
            String subject,
            String email,
            boolean rememberMe
    ) {
        super(new OAuth2Error("google_registration_required"));

        this.subject = subject;
        this.email = email;
        this.rememberMe = rememberMe;
    }
}
