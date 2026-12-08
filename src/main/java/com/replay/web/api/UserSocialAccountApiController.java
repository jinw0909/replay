package com.replay.web.api;

import com.replay.domain.user.dto.GoogleLinkAuthorization;
import com.replay.domain.user.dto.GoogleLinkRequest;
import com.replay.domain.user.dto.GoogleUnlinkRequest;
import com.replay.domain.user.service.UserSocialAccountService;
import com.replay.global.exception.ApiException;
import com.replay.global.security.AccountSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@Profile("google")
@RestController
@RequestMapping("/api/me/social")
@RequiredArgsConstructor
public class UserSocialAccountApiController {

    public static final String GOOGLE_LINK_AUTHORIZATION = "replay_google_link_authorization";

    private final UserSocialAccountService userSocialAccountService;

    private final ClientRegistrationRepository clientRegistrationRepository;

    private final AuthorizationRequestRepository<OAuth2AuthorizationRequest> googleAuthorizationRequestRepository;

    private final AccountSessionService accountSessionService;

    private final OAuth2AuthorizedClientService authorizedClientService;

    @PostMapping("/google/link")
    public ResponseEntity<Map<String, String>> linkGoogle(
            Principal principal,
            @Valid @RequestBody GoogleLinkRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {

        GoogleLinkAuthorization authorization =
                userSocialAccountService.prepareGoogleLink(
                        principal.getName(),
                        request.currentPassword()
                );

        DefaultOAuth2AuthorizationRequestResolver resolver =
                new DefaultOAuth2AuthorizationRequestResolver(
                        clientRegistrationRepository,
                        "/oauth2/authorization"
                );

        resolver.setAuthorizationRequestCustomizer(
                builder -> builder
                        .attributes(attributes ->
                                attributes.put(
                                        GOOGLE_LINK_AUTHORIZATION,
                                        authorization
                                )
                        )
                        .additionalParameters(parameters ->
                                parameters.put(
                                        "prompt",
                                        "select_account"
                                )
                        )
        );

        OAuth2AuthorizationRequest authorizationRequest =
                resolver.resolve(
                        servletRequest,
                        "google"
                );

        if (authorizationRequest == null) {

            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "error.account.google.unavailable"
            );
        }

        googleAuthorizationRequestRepository
                .saveAuthorizationRequest(
                        authorizationRequest,
                        servletRequest,
                        servletResponse
                );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of(
                        "authorizationUrl",
                        authorizationRequest
                                .getAuthorizationRequestUri()
                ));
    }

    @PostMapping("/google/unlink")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlinkGoogle(
            Authentication authentication,
            @Valid @RequestBody GoogleUnlinkRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse
    ) {

        userSocialAccountService.unlinkGoogle(
                authentication.getName(),
                request.currentPassword()
        );

        authorizedClientService.removeAuthorizedClient(
                "google",
                authentication.getName()
        );

        accountSessionService.invalidateAllSessions(
                authentication,
                servletRequest,
                servletResponse
        );
    }
}