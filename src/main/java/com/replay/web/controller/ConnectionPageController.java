package com.replay.web.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ConnectionPageController {

    @GetMapping("/connections")
    public String connections(
            Authentication authentication,
            Model model
    ) {

        boolean coach = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_COACH")
                );

        model.addAttribute("coachAccount", coach);

        return "connections";
    }
}