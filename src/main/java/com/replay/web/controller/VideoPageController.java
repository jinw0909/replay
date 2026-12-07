package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class VideoPageController {

    @GetMapping("/videos/{videoId}")
    public String detail(
            @PathVariable Long videoId,
            Model model
    ) {
        model.addAttribute("videoId", videoId);

        return "video-detail";
    }


    @GetMapping("/videos/shared")
    public String sharedVideos() {
        return "shared-videos";
    }
}