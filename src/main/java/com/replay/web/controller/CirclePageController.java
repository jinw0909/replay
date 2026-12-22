package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class CirclePageController {

    @GetMapping("/players")
    public String players() {
        return "players";
    }

    @GetMapping({"/circles", "/people"})
    public String legacyCircles() {
        return "redirect:/players";
    }
}
