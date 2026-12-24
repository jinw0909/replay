package com.replay.web.api;

import com.replay.domain.player.dto.PlayerActivityAreaRequest;
import com.replay.domain.player.dto.PlayerActivityAreaResponse;
import com.replay.domain.player.service.PlayerActivityAreaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class PlayerActivityAreaApiController {

    private final PlayerActivityAreaService activityAreaService;

    @GetMapping("/api/me/profile/activity-areas")
    public List<PlayerActivityAreaResponse> getMyAreas(
            Principal principal
    ) {

        return activityAreaService.getMyAreas(
                principal.getName()
        );
    }

    @PutMapping("/api/me/profile/activity-areas")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateAreas(
            Principal principal,
            @RequestBody PlayerActivityAreaRequest request
    ) {

        activityAreaService.updateAreas(
                principal.getName(),
                request
        );
    }

    @GetMapping("/api/players/profile/{username}/activity-areas")
    public List<PlayerActivityAreaResponse> getPublicAreas(
            Principal principal,
            @PathVariable String username
    ) {

        return activityAreaService.getPublicAreas(
                principal.getName(),
                username
        );
    }
}
