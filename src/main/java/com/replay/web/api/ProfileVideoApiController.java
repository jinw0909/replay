package com.replay.web.api;

import com.replay.domain.player.dto.ProfileVideoResponse;
import com.replay.domain.player.entity.ProfileVideoCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import com.replay.domain.player.service.ProfileVideoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ProfileVideoApiController {

    private final ProfileVideoService profileVideoService;

    @GetMapping("/api/me/profile/videos")
    public ResponseEntity<List<ProfileVideoResponse>> getMyVideos(
            Principal principal
    ) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(profileVideoService.getMyVideos(
                        principal.getName()
                ));
    }

    public record ProfileVideoOrderRequest(
            @NotNull ProfileVideoCategory category,
            @NotNull List<Long> videoIds
    ) {
    }

    @PutMapping("/api/me/profile/videos/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOrder(
            Principal principal,
            @Valid @RequestBody ProfileVideoOrderRequest request
    ) {

        profileVideoService.updateOrder(
                principal.getName(),
                request.category(),
                request.videoIds()
        );
    }

    public record ProfileVideoAddRequest(
            @NotNull ProfileVideoCategory category
    ) {
    }

    public record ProfileVideoBatchAddRequest(
            @NotNull ProfileVideoCategory category,
            @NotEmpty List<@NotNull @Positive Long> videoIds
    ) {
    }

    @PutMapping("/api/me/profile/videos/batch")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addVideos(
            Principal principal,
            @Valid @RequestBody ProfileVideoBatchAddRequest request
    ) {

        profileVideoService.addVideos(
                principal.getName(),
                request.videoIds(),
                request.category()
        );
    }

    @PutMapping("/api/me/profile/videos/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void addVideo(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody ProfileVideoAddRequest request
    ) {

        profileVideoService.addVideo(
                principal.getName(),
                videoId,
                request.category()
        );
    }

    @DeleteMapping("/api/me/profile/videos/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeVideo(
            Principal principal,
            @PathVariable Long videoId
    ) {

        profileVideoService.removeVideo(
                principal.getName(),
                videoId
        );
    }

    @PutMapping("/api/me/profile/videos/{videoId}/representative")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setRepresentative(
            Principal principal,
            @PathVariable Long videoId
    ) {

        profileVideoService.setRepresentative(
                principal.getName(),
                videoId
        );
    }

    @DeleteMapping("/api/me/profile/videos/{videoId}/representative")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clearRepresentative(
            Principal principal,
            @PathVariable Long videoId
    ) {

        profileVideoService.clearRepresentative(
                principal.getName(),
                videoId
        );
    }

    @GetMapping("/api/players/profile/{username}/videos")
    public ResponseEntity<List<ProfileVideoResponse>> getPublicVideos(
            Principal principal,
            @PathVariable String username
    ) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(profileVideoService.getPublicVideos(
                        principal.getName(),
                        username
                ));
    }

    @GetMapping("/api/players/profile/{username}/videos/{videoId}/playback")
    public ResponseEntity<Map<String, String>> playback(
            Principal principal,
            @PathVariable String username,
            @PathVariable Long videoId
    ) {

        String url = profileVideoService.getPlaybackUrl(
                principal.getName(),
                username,
                videoId
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("url", url));
    }
}
