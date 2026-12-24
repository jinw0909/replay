package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class MessagePageController {

    @GetMapping("/messages/roster-connections/{rosterConnectionId}")
    public String conversation(
            @PathVariable("rosterConnectionId") Long rosterConnectionId,
            Model model
    ) {

        model.addAttribute("rosterConnectionId", rosterConnectionId);

        return "conversation";
    }

    @GetMapping("/messages/roster-connections/{rosterConnectionId}/videos/{conversationId}/{messageId}")
    public String video(
            @PathVariable("rosterConnectionId") Long rosterConnectionId,
            @PathVariable("conversationId") Long conversationId,
            @PathVariable("messageId") Long messageId,
            Model model
    ) {

        model.addAttribute("rosterConnectionId", rosterConnectionId);
        model.addAttribute("conversationId", conversationId);
        model.addAttribute("messageId", messageId);

        return "message-video";
    }
    @GetMapping("/messages/roster-connections/{rosterConnectionId}/videos/select")
    public String selectVideo(
            @PathVariable("rosterConnectionId") Long rosterConnectionId,
            Model model
    ) {

        model.addAttribute("rosterConnectionId", rosterConnectionId);

        return "message-video-select";
    }
}
