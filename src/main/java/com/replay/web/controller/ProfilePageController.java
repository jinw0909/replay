package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ProfilePageController {

    @GetMapping("/profile")
    public String profile() {
        return "profile";
    }

    @GetMapping("/profile/password")
    public String password() {
        return "password-change";
    }
}