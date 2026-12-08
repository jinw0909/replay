package com.replay.global.security;

import com.replay.domain.user.dto.GoogleLinkAuthorization;
import com.replay.domain.user.service.UserSocialAccountService;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.authentication.OAuth2LoginAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

import static com.replay.web.api.UserSocialAccountApiController.GOOGLE_LINK_AUTHORIZATION;

@Component
@RequiredArgsConstructor
public class GoogleAuthenticationResultConverter {

    private final UserSocialAccountService userSocialAccountService;

    private final CustomUserDetailsService customUserDetailsService;

    public OAuth2AuthenticationToken convert(
            OAuth2LoginAuthenticationToken authentication
    ) {

        String registrationId = authentication
                .getClientRegistration()
                .getRegistrationId();

        if (!"google".equals(registrationId)
                || !(authentication.getPrincipal()
                instanceof OidcUser googleUser)) {

            throw error("google_invalid");
        }

        String subject = googleUser.getIdToken().getSubject();

        Object linkAuthorization = authentication
                .getAuthorizationExchange()
                .getAuthorizationRequest()
                .getAttributes()
                .get(GOOGLE_LINK_AUTHORIZATION);

        String username;

        if (linkAuthorization instanceof
                GoogleLinkAuthorization authorization) {

            Authentication currentAuthentication =
                    SecurityContextHolder
                            .getContext()
                            .getAuthentication();

            if (currentAuthentication == null
                    || !currentAuthentication.isAuthenticated()
                    || currentAuthentication instanceof
                    AnonymousAuthenticationToken) {

                throw error("google_link_session_expired");
            }

            username = currentAuthentication.getName();

            String email = Boolean.TRUE.equals(
                    googleUser.getIdToken().getEmailVerified()
            ) ? googleUser.getIdToken().getEmail() : null;

            try {

                userSocialAccountService.linkGoogle(
                        username,
                        authorization,
                        subject,
                        email
                );

            } catch (ApiException exception) {

                throw error("google_link_failed");
            }

        } else if (linkAuthorization != null) {

            throw error("google_invalid");

        } else {

            username = userSocialAccountService
                    .findGoogleUsername(subject)
                    .orElseThrow(() ->
                            error("google_not_linked")
                    );
        }

        UserDetails userDetails = customUserDetailsService
                .loadUserByUsername(username);

        if (!userDetails.isEnabled()) {
            throw error("google_account_disabled");
        }

        ReplayOidcUser principal = new ReplayOidcUser(
                userDetails,
                googleUser
        );

        return new OAuth2AuthenticationToken(
                principal,
                principal.getAuthorities(),
                registrationId
        );
    }

    private OAuth2AuthenticationException error(String code) {

        return new OAuth2AuthenticationException(
                new OAuth2Error(code)
        );
    }
}