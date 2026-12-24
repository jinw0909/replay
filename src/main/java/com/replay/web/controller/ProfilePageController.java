package com.replay.web.controller;

import com.replay.domain.player.service.PlayerSocialAccountService;
import com.replay.domain.player.service.PlayerAccountService;
import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpServletRequest;
import com.replay.global.security.GooglePasswordSetupSession;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class ProfilePageController {

    private final Environment environment;

    private final PlayerAccountService userAccountService;

    private final GooglePasswordSetupSession googlePasswordSetupSession;

    private final PlayerSocialAccountService
            userSocialAccountService;

    @GetMapping("/profile")
    public String profile() {
        return "profile";
    }

    @GetMapping("/profile/preview")
    public String previewProfile(
            Principal principal,
            Model model
    ) {

        model.addAttribute(
                "username",
                principal.getName()
        );

        model.addAttribute("preview", true);

        return "public-profile";
    }

    @GetMapping("/profile/edit")
    public String editProfile() {
        return "redirect:/profile";
    }

    @GetMapping("/profile/edit/{section}")
    public String editProfileSection(
            @PathVariable("section") String section,
            Model model
    ) {
        if ("bio".equals(section)) {
            return "redirect:/profile#portfolio-bio-section";
        }

        if ("basic".equals(section)) {
            return "redirect:/profile";
        }

        String titleKey = switch (section) {
            case "matching" -> "profile.section.playPreferences";
            case "tennis-details" -> "profile.portfolio.details";
            default -> throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND
            );
        };

        model.addAttribute("editSection", section);
        model.addAttribute("profileEditTitle", titleKey);

        return "profile-edit";
    }

    @GetMapping("/profile/videos")
    public String profileVideos() {
        return "profile-videos";
    }

    @GetMapping("/profile/activity-areas")
    public String activityAreas() {
        return "profile-activity-areas";
    }

    @GetMapping("/profile/videos/select")
    public String selectProfileVideos() {
        return "profile-video-select";
    }

    @GetMapping("/settings")
    public String settings(
            Principal principal,
            Model model
    ) {

        model.addAttribute(
                "hasPassword",
                userAccountService.hasPassword(
                        principal.getName()
                )
        );

        model.addAttribute(
                "googleEnabled",
                environment.matchesProfiles("google")
        );

        return "settings";
    }

    @GetMapping("/settings/language")
    public String language() {
        return "settings-language";
    }

    @GetMapping("/profile/password")
    public String password(
            Principal principal,
            HttpServletRequest request,
            Model model
    ) {

        if (userAccountService.hasPassword(
                principal.getName()
        )) {
            return "password-change";
        }

        model.addAttribute(
                "passwordSetupVerified",
                googlePasswordSetupSession.find(request).isPresent()
        );

        return "password-setup";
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

        model.addAttribute(
                "hasPassword",
                userAccountService.hasPassword(
                        principal.getName()
                )
        );

        return "google-account";
    }
}