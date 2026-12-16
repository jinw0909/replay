package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class NavigationPageController {

    @GetMapping("/calendar")
    public String calendar() {
        return "redirect:/?view=calendar";
    }

    @GetMapping("/messages")
    public String messages() {
        return "messages";
    }

    @GetMapping("/play")
    public String play() {
        return "play";
    }
}
