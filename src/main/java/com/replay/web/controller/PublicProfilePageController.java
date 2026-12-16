package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class PublicProfilePageController {

    @GetMapping("/users/{username}")
    public String profile(
            @PathVariable("username") String username,
            Model model
    ) {

        model.addAttribute("username", username);
        model.addAttribute("preview", false);

        return "public-profile";
    }
}
