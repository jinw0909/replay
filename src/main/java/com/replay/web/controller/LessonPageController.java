package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LessonPageController {

    @GetMapping("/lessons")
    public String lessons() {
        return "lessons";
    }
}
