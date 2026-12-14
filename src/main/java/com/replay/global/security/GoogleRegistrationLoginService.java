package com.replay.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class GoogleRegistrationLoginService {

    private final CustomUserDetailsService customUserDetailsService;

    private SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private SecurityContextRepository securityContextRepository;
    private GoogleRememberMeServices googleRememberMeServices;

    public void configure(
            SessionAuthenticationStrategy sessionAuthenticationStrategy,
            SecurityContextRepository securityContextRepository,
            RememberMeServices rememberMeServices
    ) {
        this.sessionAuthenticationStrategy =
                java.util.Objects.requireNonNull(sessionAuthenticationStrategy);

        this.securityContextRepository =
                java.util.Objects.requireNonNull(securityContextRepository);

        this.googleRememberMeServices =
                new GoogleRememberMeServices(
                        java.util.Objects.requireNonNull(rememberMeServices)
                );
    }

    public void login(
            String username,
            boolean rememberMe,
            HttpServletRequest request,
            HttpServletResponse response
    ) {

        UserDetails userDetails =
                customUserDetailsService.loadUserByUsername(username);

        if (!userDetails.isEnabled()) {
            throw new DisabledException("Account disabled");
        }

        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        userDetails,
                        null,
                        userDetails.getAuthorities()
                );

        authentication.setDetails(
                new WebAuthenticationDetailsSource()
                        .buildDetails(request)
        );

        authentication.eraseCredentials();

        sessionAuthenticationStrategy.onAuthentication(
                authentication,
                request,
                response
        );

        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);

        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(
                context,
                request,
                response
        );

        request.setAttribute(
                GoogleAuthorizationRequestRepository.REMEMBER_ME_ATTRIBUTE,
                rememberMe
        );

        googleRememberMeServices.loginSuccess(
                request,
                response,
                authentication
        );
    }
}
