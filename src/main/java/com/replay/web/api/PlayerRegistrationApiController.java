package com.replay.web.api;

import com.replay.domain.player.dto.PlayerRegistrationRequest;
import com.replay.domain.player.service.PlayerRegistrationService;
import com.replay.global.security.RegistrationRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
public class PlayerRegistrationApiController {

    private final PlayerRegistrationService userRegistrationService;

    private final RegistrationRateLimiter registrationRateLimiter;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void register(
            @Valid @RequestBody PlayerRegistrationRequest request,
            HttpServletRequest servletRequest
    ) {

        registrationRateLimiter.check(
                servletRequest.getRemoteAddr()
        );

        userRegistrationService.register(request);
    }
}