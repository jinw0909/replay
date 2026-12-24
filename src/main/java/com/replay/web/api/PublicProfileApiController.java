package com.replay.web.api;

import com.replay.domain.player.dto.PublicProfileResponse;
import com.replay.domain.player.dto.PlayerSearchResponse;
import com.replay.domain.player.service.PublicProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/players")
public class PublicProfileApiController {

    private final PublicProfileService publicProfileService;

    @GetMapping("/search")
    public List<PlayerSearchResponse> searchUsers(
            Principal principal,
            @RequestParam("username") String username
    ) {

        return publicProfileService.searchUsers(
                principal.getName(),
                username
        );
    }

    @GetMapping("/profile/{username}")
    public PublicProfileResponse getProfile(
            Principal principal,
            @PathVariable("username") String username
    ) {

        return publicProfileService.getProfile(
                principal.getName(),
                username
        );
    }
}
