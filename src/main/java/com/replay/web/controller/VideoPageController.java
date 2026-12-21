package com.replay.web.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class VideoPageController {

    @GetMapping("/videos/{videoId}")
    public String detail(
            @PathVariable Long videoId,
            @RequestParam(name = "source", required = false) String source,
            Model model
    ) {
        model.addAttribute("videoId", videoId);

        boolean profileSource =
                "profile-manage".equals(source)
                || "profile-select".equals(source);

        model.addAttribute(
                "videoDetailNav",
                profileSource ? "profile" : "video-detail"
        );

        return "video-detail";
    }


    @GetMapping("/videos/shared")
    public String sharedVideos() {
        return "shared-videos";
    }
}