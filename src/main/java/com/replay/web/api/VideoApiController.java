package com.replay.web.api;

import com.replay.domain.video.dto.*;
import com.replay.domain.video.service.VideoService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/videos")
@RequiredArgsConstructor
public class VideoApiController {

    private final VideoService videoService;

    @PostMapping("/upload/init")
    public ResponseEntity<VideoUploadInitResponse> initUpload(
            Principal principal,
            @Valid @RequestBody VideoUploadInitRequest request
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.initUpload(
                        principal.getName(),
                        request
                ));
    }

    @PostMapping("/{videoId}/upload/complete")
    public ResponseEntity<Void> completeUpload(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoUploadCompleteRequest request
    ) {
        videoService.completeUpload(
                principal.getName(),
                videoId,
                request
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{videoId}")
    public ResponseEntity<VideoSummaryResponse> getVideo(
            Principal principal,
            @PathVariable Long videoId
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.getVideo(
                        principal.getName(),
                        videoId
                ));
    }

    @GetMapping("/{videoId}/playback")
    public ResponseEntity<Map<String, String>> playback(
            Principal principal,
            @PathVariable Long videoId
    ) {
        String url = videoService.getPlaybackUrl(
                principal.getName(),
                videoId
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("url", url));
    }

    @GetMapping
    public ResponseEntity<VideoPageResponse> getVideos(
            Principal principal,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size,

            @RequestParam(required = false)
            String category,

            @RequestParam(defaultValue = "false")
            boolean unsorted,

            @RequestParam(defaultValue = "false")
            boolean favorite,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.getVideos(
                        principal.getName(),
                        page,
                        size,
                        category,
                        unsorted,
                        favorite,
                        date
                ));
    }

    @DeleteMapping("/{videoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteVideo(
            @PathVariable Long videoId,
            Principal principal
    ) {
        videoService.deleteVideo(
                principal.getName(),
                videoId
        );
    }

    @PostMapping(
            value = "/{videoId}/thumbnail",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void uploadThumbnail(
            @PathVariable Long videoId,
            @RequestParam("file") MultipartFile file,
            Principal principal
    ) {

        videoService.uploadThumbnail(
                principal.getName(),
                videoId,
                file
        );
    }

    @PutMapping("/{videoId}/metadata")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateMetadata(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoMetadataUpdateRequest request
    ) {

        videoService.updateMetadata(
                principal.getName(),
                videoId,
                request
        );
    }

    @PutMapping("/{videoId}/metadata/categories")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCategories(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoCategoryUpdateRequest request
    ) {

        videoService.updateCategories(
                principal.getName(),
                videoId,
                request
        );
    }

    @PutMapping("/{videoId}/metadata/captured-at")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCapturedAt(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoCapturedAtUpdateRequest request
    ) {

        videoService.updateCapturedAt(
                principal.getName(),
                videoId,
                request
        );
    }

    @PutMapping("/{videoId}/metadata/memo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateMemo(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoMemoUpdateRequest request
    ) {

        videoService.updateMemo(
                principal.getName(),
                videoId,
                request
        );
    }

    @PatchMapping("/{videoId}/favorite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateFavorite(
            Principal principal,
            @PathVariable Long videoId,
            @Valid @RequestBody VideoFavoriteUpdateRequest request
    ) {

        videoService.updateFavorite(
                principal.getName(),
                videoId,
                request
        );
    }

    @GetMapping("/{videoId}/navigation")
    public VideoNavigationResponse getNavigation(
            Principal principal,
            @PathVariable Long videoId,
            @RequestParam(required = false)
            String category,
            @RequestParam(defaultValue = "false")
            boolean unsorted,
            @RequestParam(defaultValue = "false")
            boolean favorite,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {

        return videoService.getNavigation(
                principal.getName(),
                videoId,
                category,
                unsorted,
                favorite,
                date
        );
    }

    @GetMapping("/{videoId}/sharing")
    public ResponseEntity<VideoSharingResponse> getSharing(
            Principal principal,
            @PathVariable Long videoId
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.getSharing(
                        principal.getName(),
                        videoId
                ));
    }

    @GetMapping("/shared")
    public ResponseEntity<VideoPageResponse> getSharedVideos(
            Principal principal,

            @RequestParam(defaultValue = "0")
            int page,

            @RequestParam(defaultValue = "20")
            int size
    ) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.getSharedVideos(
                        principal.getName(),
                        page,
                        size
                ));
    }

    @GetMapping("/calendar")
    public ResponseEntity<VideoCalendarResponse> getCalendar(
            Principal principal,

            @RequestParam
            @DateTimeFormat(pattern = "uuuu-MM")
            YearMonth month,

            @RequestParam(required = false)
            String category,

            @RequestParam(defaultValue = "false")
            boolean unsorted,

            @RequestParam(defaultValue = "false")
            boolean favorite
    ) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(videoService.getCalendar(
                        principal.getName(),
                        month,
                        category,
                        unsorted,
                        favorite
                ));
    }


    public record LatestLibraryDateResponse(LocalDate date) {
    }

    @GetMapping("/calendar/latest")
    public ResponseEntity<LatestLibraryDateResponse> getLatestLibraryDate(
            Principal principal
    ) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new LatestLibraryDateResponse(
                        videoService.getLatestLibraryDate(
                                principal.getName()
                        )
                ));
    }

}
