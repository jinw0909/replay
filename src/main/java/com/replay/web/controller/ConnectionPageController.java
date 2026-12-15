package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ConnectionPageController {

    @GetMapping("/connections")
    public String connections(Model model) {

        model.addAttribute("lessonPage", false);

        return "connections";
    }

    @GetMapping("/lessons")
    public String lessons(Model model) {

        model.addAttribute("lessonPage", true);

        return "connections";
    }
}
