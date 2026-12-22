package com.replay.web.api;

import com.replay.domain.player.dto.PlayerRelationshipResponse;
import com.replay.domain.player.service.PlayerRelationshipQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/players")
public class PlayerApiController {

    private final PlayerRelationshipQueryService relationshipService;

    @GetMapping("/{username}/relationship")
    public PlayerRelationshipResponse getRelationship(
            Principal principal,
            @PathVariable("username") String username
    ) {

        return relationshipService.getRelationship(
                principal.getName(),
                username
        );
    }
}
