package com.replay.global.security;

import com.replay.domain.player.service.PlayerSocialAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.authentication.OAuth2LoginAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

import static com.replay.web.api.PlayerSocialAccountApiController.GOOGLE_LINK_AUTHORIZATION;
import static com.replay.web.api.PlayerSocialAccountApiController.GOOGLE_PASSWORD_SETUP_AUTHORIZATION;

@Component
@RequiredArgsConstructor
public class GoogleAuthenticationResultConverter {

    private final PlayerSocialAccountService userSocialAccountService;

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

        if (subject == null
                || subject.isBlank()
                || subject.length() > 255) {
            throw error("google_invalid");
        }

        Object linkAuthorization = authentication
                .getAuthorizationExchange()
                .getAuthorizationRequest()
                .getAttributes()
                .get(GOOGLE_LINK_AUTHORIZATION);

        Object passwordSetupAuthorization = authentication
                .getAuthorizationExchange()
                .getAuthorizationRequest()
                .getAttributes()
                .get(GOOGLE_PASSWORD_SETUP_AUTHORIZATION);

        if (passwordSetupAuthorization != null
                || linkAuthorization != null) {

            throw error("google_verification_invalid");
        }

        String username = userSocialAccountService
                .findGoogleUsername(subject)
                .orElseGet(() -> {

                    String email = Boolean.TRUE.equals(
                            googleUser.getIdToken().getEmailVerified()
                    ) ? googleUser.getIdToken().getEmail() : null;

                    boolean rememberMe = Boolean.TRUE.equals(
                            authentication
                                    .getAuthorizationExchange()
                                    .getAuthorizationRequest()
                                    .getAttributes()
                                    .get(GoogleAuthorizationRequestRepository
                                            .REMEMBER_ME_ATTRIBUTE)
                    );

                    throw new GoogleRegistrationRequiredException(
                            subject,
                            email,
                            rememberMe
                    );
                });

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