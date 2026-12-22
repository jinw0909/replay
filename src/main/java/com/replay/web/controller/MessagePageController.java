package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class MessagePageController {

    @GetMapping("/messages/connections/{connectionId}")
    public String conversation(
            @PathVariable("connectionId") Long connectionId,
            Model model
    ) {

        model.addAttribute("connectionId", connectionId);

        return "conversation";
    }
}
