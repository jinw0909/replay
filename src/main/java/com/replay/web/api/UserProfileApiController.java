package com.replay.web.api;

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