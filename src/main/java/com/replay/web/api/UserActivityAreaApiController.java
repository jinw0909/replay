package com.replay.web.api;

import com.replay.domain.user.dto.UserActivityAreaRequest;
import com.replay.domain.user.dto.UserActivityAreaResponse;
import com.replay.domain.user.service.UserActivityAreaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class UserActivityAreaApiController {

    private final UserActivityAreaService activityAreaService;

    @GetMapping("/api/me/profile/activity-areas")
    public List<UserActivityAreaResponse> getMyAreas(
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
            @RequestBody UserActivityAreaRequest request
    ) {

        activityAreaService.updateAreas(
                principal.getName(),
                request
        );
    }

    @GetMapping("/api/users/profile/{username}/activity-areas")
    public List<UserActivityAreaResponse> getPublicAreas(
            Principal principal,
            @PathVariable String username
    ) {

        return activityAreaService.getPublicAreas(
                principal.getName(),
                username
        );
    }
}
