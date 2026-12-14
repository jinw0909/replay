package com.replay.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

public class GoogleAuthorizationRequestRepository
        implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

    public static final String REMEMBER_ME_ATTRIBUTE =
            "replay_google_remember_me";

    private final HttpSessionOAuth2AuthorizationRequestRepository delegate =
            new HttpSessionOAuth2AuthorizationRequestRepository();

    @Override
    public @Nullable OAuth2AuthorizationRequest loadAuthorizationRequest(
            HttpServletRequest request
    ) {
        return delegate.loadAuthorizationRequest(request);
    }

    @Override
    public void saveAuthorizationRequest(
            @Nullable OAuth2AuthorizationRequest authorizationRequest,
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        if (authorizationRequest != null) {

            var session = request.getSession(false);

            if (session != null) {
                session.removeAttribute(
                        GoogleRegistrationSession.SESSION_ATTRIBUTE
                );

                session.removeAttribute(
                        GooglePasswordSetupSession.SESSION_ATTRIBUTE
                );
            }

            boolean rememberMe =
                    "GET".equals(request.getMethod())
                            && request.getRequestURI().equals(
                            request.getContextPath()
                                    + "/oauth2/authorization/google"
                    )
                            && "true".equals(
                            request.getParameter("remember-me")
                    );

            authorizationRequest =
                    OAuth2AuthorizationRequest
                            .from(authorizationRequest)
                            .attributes(attributes ->
                                    attributes.put(
                                            REMEMBER_ME_ATTRIBUTE,
                                            rememberMe
                                    )
                            )
                            .build();
        }

        delegate.saveAuthorizationRequest(
                authorizationRequest,
                request,
                response
        );
    }

    @Override
    public @Nullable OAuth2AuthorizationRequest removeAuthorizationRequest(
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        OAuth2AuthorizationRequest authorizationRequest =
                delegate.removeAuthorizationRequest(
                        request,
                        response
                );

        if (authorizationRequest != null) {

            request.setAttribute(
                    REMEMBER_ME_ATTRIBUTE,
                    authorizationRequest.getAttributes()
                            .get(REMEMBER_ME_ATTRIBUTE)
            );
        }

        return authorizationRequest;
    }
}