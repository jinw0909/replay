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

    @GetMapping("/messages/connections/{connectionId}/videos/{conversationId}/{messageId}")
    public String video(
            @PathVariable("connectionId") Long connectionId,
            @PathVariable("conversationId") Long conversationId,
            @PathVariable("messageId") Long messageId,
            Model model
    ) {

        model.addAttribute("connectionId", connectionId);
        model.addAttribute("conversationId", conversationId);
        model.addAttribute("messageId", messageId);

        return "message-video";
    }
    @GetMapping("/messages/connections/{connectionId}/videos/select")
    public String selectVideo(
            @PathVariable("connectionId") Long connectionId,
            Model model
    ) {

        model.addAttribute("connectionId", connectionId);

        return "message-video-select";
    }
}
