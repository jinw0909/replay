package com.replay.web.api;

import com.replay.domain.user.dto.PublicProfileResponse;
import com.replay.domain.user.dto.UserSearchResponse;
import com.replay.domain.user.service.PublicProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/users")
public class PublicProfileApiController {

    private final PublicProfileService publicProfileService;

    @GetMapping("/search")
    public List<UserSearchResponse> searchUsers(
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
