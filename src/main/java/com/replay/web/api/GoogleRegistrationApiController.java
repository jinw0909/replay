package com.replay.web.api;

import com.replay.domain.player.dto.GoogleRegistrationAuthorization;
import com.replay.domain.player.dto.GoogleRegistrationRequest;
import com.replay.domain.player.service.PlayerRegistrationService;
import com.replay.global.exception.ApiException;
import com.replay.global.security.GoogleRegistrationSession;
import com.replay.global.security.RegistrationRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.replay.global.security.GoogleRegistrationLoginService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@Profile("google")
@RequestMapping("/api/auth/register/google")
public class GoogleRegistrationApiController {

    private final PlayerRegistrationService userRegistrationService;
    private final GoogleRegistrationSession googleRegistrationSession;
    private final RegistrationRateLimiter registrationRateLimiter;
    private final GoogleRegistrationLoginService googleRegistrationLoginService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public void register(
            @Valid @RequestBody GoogleRegistrationRequest request,
            HttpServletRequest servletRequest,
            HttpServletResponse servletResponse,
            Principal principal
    ) {

        if (principal != null) {
            googleRegistrationSession.clear(servletRequest);

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.google.alreadyAuthenticated"
            );
        }

        GoogleRegistrationAuthorization authorization =
                googleRegistrationSession.find(servletRequest)
                        .orElseThrow(() -> new ApiException(
                                HttpStatus.BAD_REQUEST,
                                "error.registration.google.expired"
                        ));

        registrationRateLimiter.check(
                servletRequest.getRemoteAddr()
        );

        String username = userRegistrationService.registerGoogle(
                request,
                authorization
        );

        googleRegistrationSession.clear(servletRequest);

        googleRegistrationLoginService.login(
                username,
                authorization.rememberMe(),
                servletRequest,
                servletResponse
        );
    }

    @PostMapping("/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(HttpServletRequest request) {
        googleRegistrationSession.clear(request);
    }
}
