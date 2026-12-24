package com.replay.global.security;

import com.replay.domain.player.dto.GoogleLinkAuthorization;
import com.replay.domain.player.dto.GooglePasswordSetupAuthorization;
import com.replay.domain.player.service.PlayerAccountService;
import com.replay.domain.player.service.PlayerSocialAccountService;
import com.replay.global.exception.ApiException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2LoginAuthenticationToken;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.oidc.authentication.OidcAuthorizationCodeAuthenticationProvider;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationExchange;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationResponse;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

import static com.replay.web.api.PlayerSocialAccountApiController
        .GOOGLE_LINK_AUTHORIZATION;
import static com.replay.web.api.PlayerSocialAccountApiController
        .GOOGLE_PASSWORD_SETUP_AUTHORIZATION;

public class GoogleAccountVerificationFilter
        extends OncePerRequestFilter {

    private final AuthorizationRequestRepository<OAuth2AuthorizationRequest>
            authorizationRequestRepository;

    private final ClientRegistrationRepository clientRegistrationRepository;
    private final PlayerAccountService userAccountService;
    private final PlayerSocialAccountService userSocialAccountService;
    private final GooglePasswordSetupSession passwordSetupSession;

    private final OidcAuthorizationCodeAuthenticationProvider provider =
            new OidcAuthorizationCodeAuthenticationProvider(
                    new RestClientAuthorizationCodeTokenResponseClient(),
                    new OidcUserService()
            );

    public GoogleAccountVerificationFilter(
            AuthorizationRequestRepository<OAuth2AuthorizationRequest>
                    authorizationRequestRepository,
            ClientRegistrationRepository clientRegistrationRepository,
            PlayerAccountService userAccountService,
            PlayerSocialAccountService userSocialAccountService,
            GooglePasswordSetupSession passwordSetupSession
    ) {
        this.authorizationRequestRepository =
                authorizationRequestRepository;
        this.clientRegistrationRepository =
                clientRegistrationRepository;
        this.userAccountService = userAccountService;
        this.userSocialAccountService = userSocialAccountService;
        this.passwordSetupSession = passwordSetupSession;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        if (!"GET".equals(request.getMethod())
                || !"/login/oauth2/code/google".equals(
                        request.getServletPath()
                )) {

            filterChain.doFilter(request, response);
            return;
        }

        OAuth2AuthorizationRequest authorizationRequest =
                authorizationRequestRepository
                        .loadAuthorizationRequest(request);

        if (authorizationRequest == null) {
            filterChain.doFilter(request, response);
            return;
        }

        Object linkAuthorization =
                authorizationRequest.getAttributes()
                        .get(GOOGLE_LINK_AUTHORIZATION);

        Object passwordSetupAuthorization =
                authorizationRequest.getAttributes()
                        .get(GOOGLE_PASSWORD_SETUP_AUTHORIZATION);

        if (linkAuthorization == null
                && passwordSetupAuthorization == null) {

            filterChain.doFilter(request, response);
            return;
        }

        boolean passwordSetup = passwordSetupAuthorization != null;

        authorizationRequest =
                authorizationRequestRepository
                        .removeAuthorizationRequest(request, response);

        passwordSetupSession.clear(request);

        var currentAuthentication =
                SecurityContextHolder.getContext()
                        .getAuthentication();

        if (currentAuthentication == null
                || !currentAuthentication.isAuthenticated()
                || currentAuthentication instanceof
                        AnonymousAuthenticationToken) {

            response.sendRedirect(
                    request.getContextPath() + "/login"
            );
            return;
        }

        boolean validAuthorization;

        if (passwordSetup) {

            validAuthorization =
                    linkAuthorization == null
                    && passwordSetupAuthorization instanceof
                            GooglePasswordSetupAuthorization setup
                    && !setup.isExpired();

        } else {

            validAuthorization =
                    linkAuthorization instanceof
                            GoogleLinkAuthorization link
                    && link.expiresAt().isAfter(Instant.now());
        }

        if (authorizationRequest == null
                || !validAuthorization
                || request.getParameter("error") != null
                || request.getParameter("code") == null
                || request.getParameter("state") == null) {

            redirectFailure(request, response, passwordSetup, false);
            return;
        }

        try {

            var registration =
                    clientRegistrationRepository
                            .findByRegistrationId("google");

            var authorizationResponse =
                    OAuth2AuthorizationResponse
                            .success(request.getParameter("code"))
                            .state(request.getParameter("state"))
                            .redirectUri(
                                    authorizationRequest.getRedirectUri()
                            )
                            .build();

            var authentication =
                    new OAuth2LoginAuthenticationToken(
                            registration,
                            new OAuth2AuthorizationExchange(
                                    authorizationRequest,
                                    authorizationResponse
                            )
                    );

            var result = provider.authenticate(authentication);

            if (result == null
                    || !(result.getPrincipal() instanceof OidcUser googleUser)) {

                redirectFailure(request, response, passwordSetup, false);
                return;
            }

            String username = currentAuthentication.getName();
            String subject = googleUser.getIdToken().getSubject();

            if (subject == null
                    || subject.isBlank()
                    || subject.length() > 255) {

                redirectFailure(request, response, passwordSetup, false);
                return;
            }

            if (passwordSetup) {

                var verified =
                        userAccountService.verifyPasswordSetup(
                                username,
                                (GooglePasswordSetupAuthorization)
                                        passwordSetupAuthorization,
                                subject
                        );

                passwordSetupSession.save(request, verified);

                response.sendRedirect(
                        request.getContextPath() + "/profile/password"
                );

            } else {

                String email = Boolean.TRUE.equals(
                        googleUser.getIdToken().getEmailVerified()
                ) ? googleUser.getIdToken().getEmail() : null;

                userSocialAccountService.linkGoogle(
                        username,
                        (GoogleLinkAuthorization) linkAuthorization,
                        subject,
                        email
                );

                response.sendRedirect(
                        request.getContextPath()
                                + "/profile/google?googleLinked"
                );
            }

        } catch (ApiException exception) {

            boolean alreadyUsed =
                    "error.account.google.alreadyUsed".equals(
                            exception.getReason()
                    );

            redirectFailure(
                    request,
                    response,
                    passwordSetup,
                    alreadyUsed
            );

        } catch (AuthenticationException exception) {

            redirectFailure(request, response, passwordSetup, false);
        }
    }

    private void redirectFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            boolean passwordSetup,
            boolean alreadyUsed
    ) throws IOException {

        passwordSetupSession.clear(request);

        String target;

        if (passwordSetup) {
            target = "/profile/password?googleVerificationFailed";
        } else if (alreadyUsed) {
            target = "/profile/google?googleLinkAlreadyUsed";
        } else {
            target = "/profile/google?googleLinkFailed";
        }

        response.sendRedirect(
                request.getContextPath() + target
        );
    }
}
