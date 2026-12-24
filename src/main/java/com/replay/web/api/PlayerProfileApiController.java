package com.replay.web.api;

import com.replay.domain.player.dto.ProfileSectionUpdateRequests;
import com.replay.domain.player.dto.PlayerProfileResponse;
import com.replay.domain.player.dto.PlayerProfileUpdateRequest;
import com.replay.domain.player.service.PlayerProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/profile")
public class PlayerProfileApiController {

    private final PlayerProfileService userProfileService;

    @GetMapping
    public PlayerProfileResponse getProfile(
            Principal principal
    ) {

        return userProfileService.getProfile(
                principal.getName()
        );
    }

    @PutMapping
    public PlayerProfileResponse updateProfile(
            Principal principal,
            @Valid @RequestBody PlayerProfileUpdateRequest request
    ) {

        return userProfileService.updateProfile(
                principal.getName(),
                request
        );
    }

    @PutMapping("/basic")
    public PlayerProfileResponse updateBasic(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Basic request
    ) {
        return userProfileService.updateBasic(
                principal.getName(),
                request
        );
    }

    @PutMapping("/matching")
    public PlayerProfileResponse updateMatching(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Matching request
    ) {
        return userProfileService.updateMatching(
                principal.getName(),
                request
        );
    }

    @PutMapping("/tennis-details")
    public PlayerProfileResponse updateTennisDetails(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.TennisDetails request
    ) {
        return userProfileService.updateTennisDetails(
                principal.getName(),
                request
        );
    }

    @PutMapping("/bio")
    public PlayerProfileResponse updateBio(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Bio request
    ) {
        return userProfileService.updateBio(
                principal.getName(),
                request
        );
    }

    @PutMapping("/tennis-details/visibility")
    public PlayerProfileResponse updateTennisDetailsVisibility(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Visibility request
    ) {
        return userProfileService.updateTennisDetailsVisibility(
                principal.getName(),
                request
        );
    }

    @PostMapping("/image")
    public PlayerProfileResponse uploadProfileImage(
            Principal principal,
            @RequestParam("file") MultipartFile file
    ) {

        return userProfileService.uploadProfileImage(
                principal.getName(),
                file
        );
    }

    @DeleteMapping("/image")
    public PlayerProfileResponse deleteProfileImage(
            Principal principal
    ) {

        return userProfileService.deleteProfileImage(
                principal.getName()
        );
    }
}