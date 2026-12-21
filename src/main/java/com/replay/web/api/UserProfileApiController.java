package com.replay.web.api;

import com.replay.domain.user.dto.ProfileSectionUpdateRequests;
import com.replay.domain.user.dto.UserProfileResponse;
import com.replay.domain.user.dto.UserProfileUpdateRequest;
import com.replay.domain.user.service.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/me/profile")
public class UserProfileApiController {

    private final UserProfileService userProfileService;

    @GetMapping
    public UserProfileResponse getProfile(
            Principal principal
    ) {

        return userProfileService.getProfile(
                principal.getName()
        );
    }

    @PutMapping
    public UserProfileResponse updateProfile(
            Principal principal,
            @Valid @RequestBody UserProfileUpdateRequest request
    ) {

        return userProfileService.updateProfile(
                principal.getName(),
                request
        );
    }

    @PutMapping("/basic")
    public UserProfileResponse updateBasic(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Basic request
    ) {
        return userProfileService.updateBasic(
                principal.getName(),
                request
        );
    }

    @PutMapping("/matching")
    public UserProfileResponse updateMatching(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Matching request
    ) {
        return userProfileService.updateMatching(
                principal.getName(),
                request
        );
    }

    @PutMapping("/tennis-details")
    public UserProfileResponse updateTennisDetails(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.TennisDetails request
    ) {
        return userProfileService.updateTennisDetails(
                principal.getName(),
                request
        );
    }

    @PutMapping("/bio")
    public UserProfileResponse updateBio(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Bio request
    ) {
        return userProfileService.updateBio(
                principal.getName(),
                request
        );
    }

    @PutMapping("/tennis-details/visibility")
    public UserProfileResponse updateTennisDetailsVisibility(
            Principal principal,
            @Valid @RequestBody ProfileSectionUpdateRequests.Visibility request
    ) {
        return userProfileService.updateTennisDetailsVisibility(
                principal.getName(),
                request
        );
    }

    @PostMapping("/image")
    public UserProfileResponse uploadProfileImage(
            Principal principal,
            @RequestParam("file") MultipartFile file
    ) {

        return userProfileService.uploadProfileImage(
                principal.getName(),
                file
        );
    }

    @DeleteMapping("/image")
    public UserProfileResponse deleteProfileImage(
            Principal principal
    ) {

        return userProfileService.deleteProfileImage(
                principal.getName()
        );
    }
}