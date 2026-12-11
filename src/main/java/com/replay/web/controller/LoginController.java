package com.replay.web.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class LoginController {
    private final Environment environment;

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
}
