package com.replay.web.controller;

import com.replay.global.security.GoogleRegistrationSession;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class LoginController {

    private final Environment environment;
    private final GoogleRegistrationSession googleRegistrationSession;

    @GetMapping("/login")
    public String login(Model model) {

        model.addAttribute(
                "googleEnabled",
                environment.matchesProfiles("google")
        );

        return "auth/login";
    }

    @GetMapping("/register")
    public String register() {
        return "auth/register";
    }

    @GetMapping("/register/google")
    public String registerGoogle(
            HttpServletRequest request,
            Principal principal
    ) {

        if (principal != null) {
            googleRegistrationSession.clear(request);
            return "redirect:/";
        }

        if (!environment.matchesProfiles("google")
                || googleRegistrationSession.find(request).isEmpty()) {

            return "redirect:/login?googleRegistrationExpired";
        }

        return "auth/register-google";
    }
}
