package com.replay.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.RememberMeServices;

@RequiredArgsConstructor
public class GoogleRememberMeServices
        implements RememberMeServices {

    private final RememberMeServices delegate;

    @Override
    public @Nullable Authentication autoLogin(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        return delegate.autoLogin(request, response);
    }

    @Override
    public void loginFail(
            HttpServletRequest request,
            HttpServletResponse response
    ) {
        delegate.loginFail(request, response);
    }

    @Override
    public void loginSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) {

        boolean rememberMe = Boolean.TRUE.equals(
                request.getAttribute(
                        GoogleAuthorizationRequestRepository
                                .REMEMBER_ME_ATTRIBUTE
                )
        );

        if (!rememberMe) {
            return;
        }

        HttpServletRequestWrapper wrappedRequest =
                new HttpServletRequestWrapper(request) {

                    @Override
                    public String getParameter(String name) {

                        if ("remember-me".equals(name)) {
                            return "true";
                        }

                        return super.getParameter(name);
                    }
                };

        delegate.loginSuccess(
                wrappedRequest,
                response,
                authentication
        );
    }
}