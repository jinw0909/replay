package com.replay.web.controller;

import com.replay.domain.user.service.UserSocialAccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class ProfilePageController {

    private final Environment environment;

    private final UserSocialAccountService
            userSocialAccountService;

    @GetMapping("/profile")
    public String profile(Model model) {

        model.addAttribute(
                "googleEnabled",
                environment.matchesProfiles("google")
        );

        return "profile";
    }

    @GetMapping("/profile/password")
    public String password() {

        return "password-change";
    }

    @GetMapping("/profile/google")
    public String google(
            Principal principal,
            Model model
    ) {

        if (!environment.matchesProfiles("google")) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND
            );
        }

        model.addAttribute(
                "googleAccount",
                userSocialAccountService
                        .getGoogleAccountStatus(
                                principal.getName()
                        )
        );

        return "google-account";
    }
}