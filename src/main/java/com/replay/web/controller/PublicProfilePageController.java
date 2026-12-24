package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class PublicProfilePageController {

    @GetMapping("/players/{username}")
    public String profile(
            @PathVariable("username") String username,
            @RequestParam(name = "from", required = false) String from,
            Model model
    ) {

        model.addAttribute("username", username);
        model.addAttribute("preview", false);
        model.addAttribute("fromPlayers", "players".equals(from));

        return "public-profile";
    }
}
