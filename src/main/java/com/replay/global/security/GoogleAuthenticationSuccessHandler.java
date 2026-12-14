package com.replay.global.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.savedrequest.RequestCache;

import java.io.IOException;

public class GoogleAuthenticationSuccessHandler
        extends SavedRequestAwareAuthenticationSuccessHandler {

    private final GooglePasswordSetupSession passwordSetupSession;

    public GoogleAuthenticationSuccessHandler(
            GooglePasswordSetupSession passwordSetupSession,
            RequestCache requestCache
    ) {
        this.passwordSetupSession = passwordSetupSession;

        setRequestCache(requestCache);
        setDefaultTargetUrl("/");
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws ServletException, IOException {

        passwordSetupSession.clear(request);

        super.onAuthenticationSuccess(
                request,
                response,
                authentication
        );
    }
}
