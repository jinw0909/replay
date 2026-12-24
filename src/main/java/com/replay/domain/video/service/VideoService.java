package com.replay.domain.video.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.entity.Category;
import com.replay.domain.category.repository.CategoryRepository;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.domain.player.repository.ProfileVideoRepository;
import com.replay.domain.video.dto.*;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import com.replay.domain.video.repository.VideoAccessGrantRepository;
import com.replay.domain.video.repository.VideoRepository;
import com.replay.infra.storage.s3.S3Service;

import com.replay.global.exception.ApiException;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VideoService {

    private final VideoRepository videoRepository;
    private final PlayerRepository playerRepository;
    private final CategoryRepository categoryRepository;
    private final VideoCategoryQueryService videoCategoryQueryService;
    private final S3Service s3Service;
    private final VideoAccessGrantRepository videoAccessGrantRepository;
    private final ProfileVideoRepository profileVideoRepository;

    @Transactional
    public VideoUploadInitResponse initUpload(
            String username,
            VideoUploadInitRequest request
    ) {
        Player owner = findUser(username);

        String sha256 = request.sha256()
                .toLowerCase(Locale.ROOT);

        Video video = videoRepository
                .findByOwner_IdAndSha256(owner.getId(), sha256)
                .orElse(null);

        if (video != null) {

            if (video.getStatus() != VideoStatus.PENDING) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.video.duplicate"
                );
            }

            if (video.getSizeBytes() != request.sizeBytes()
                    || !video.getContentType()
                    .equals(request.contentType())) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.video.uploadMismatch"
                );
            }

        } else {

            String storageKey = "videos/"
                    + owner.getId() + "/"
                    + UUID.randomUUID();

            video = new Video(
                    owner,
                    storageKey,
                    request.originalFilename(),
                    request.contentType(),
                    request.sizeBytes(),
                    sha256
            );

            try {
                video = videoRepository.saveAndFlush(video);
            } catch (DataIntegrityViolationException e) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.video.uploadConflict",
                        e
                );
            }
        }

        PresignedPutObjectRequest presigned =
                s3Service.presignUpload(
                        video.getStorageKey(),
                        video.getContentType(),
                        video.getSha256()
                );

        Map<String, List<String>> headers = new HashMap<>();

        presigned.signedHeaders().forEach((name, values) -> {
            if (!name.equalsIgnoreCase("host")
                    && !name.equalsIgnoreCase("content-length")) {
                headers.put(name, values);
            }
        });

        return new VideoUploadInitResponse(
                video.getId(),
                presigned.url().toString(),
                headers,
                presigned.expiration()
        );
    }

    @Transactional
    public void completeUpload(
            String username,
            Long videoId,
            VideoUploadCompleteRequest request
    ) {
        Video video = findOwnedVideoForUpdate(username, videoId);

        if (video.getStatus() == VideoStatus.READY) {
            return;
        }

        if (video.getStatus() != VideoStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.uploadUnavailable"
            );
        }

        HeadObjectResponse metadata;

        try {
            metadata = s3Service.getObjectMetadata(
                    video.getStorageKey()
            );
        } catch (S3Exception e) {
            if (e.statusCode() == 404 || e.statusCode() == 403) {
                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.video.uploadNotFound"
                );
            }
            throw e;
        }

        if (metadata.contentLength() == null
                || metadata.contentLength() != video.getSizeBytes()) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.sizeMismatch"
            );
        }

        if (!Objects.equals(
                metadata.contentType(),
                video.getContentType()
        )) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.typeMismatch"
            );
        }

        String expectedChecksum =
                Base64.getEncoder().encodeToString(
                        HexFormat.of().parseHex(video.getSha256())
                );

        if (!expectedChecksum.equals(metadata.checksumSHA256())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.checksumMismatch"
            );
        }

        video.initializeCapturedAt(request.capturedAt());

        video.markReady(request.durationMs(), null);
    }


    public VideoSummaryResponse getVideo(
            String username,
            Long videoId
    ) {

        Player player = findUser(username);

        Video video = findAccessibleVideo(
                player.getId(),
                videoId
        );

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        boolean ownedByMe = video.getOwner().getId()
                .equals(player.getId());

        Map<Long, List<CategoryResponse>> categoryMap =
                videoCategoryQueryService.getCategoryMap(List.of(videoId));

        return toVideoSummary(
                video,
                categoryMap.getOrDefault(
                        videoId,
                        List.of()
                ),
                ownedByMe
        );
    }

    public String getPlaybackUrl(
            String username,
            Long videoId
    ) {

        Player player = findUser(username);

        Video video = findAccessibleVideo(
                player.getId(),
                videoId
        );

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.playbackUnavailable"
            );
        }

        return s3Service.presignPlayback(
                video.getStorageKey()
        );
    }

    private Player findUser(String username) {
        return playerRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED
                        )
                );
    }

    private Video findOwnedVideo(
            String username,
            Long videoId
    ) {
        Player player = findUser(username);

        return videoRepository
                .findByIdAndOwner_Id(videoId, player.getId())
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.NOT_FOUND,
                                "error.video.notFound"
                        )
                );
    }


    public VideoPageResponse getVideos(
            String username,
            int page,
            int size,
            String category,
            boolean unsorted,
            boolean favorite
    ) {
        return getVideos(
                username, page, size,
                category, unsorted, favorite, null
        );
    }

    public VideoPageResponse getVideos(
            String username,
            int page,
            int size,
            String category,
            boolean unsorted,
            boolean favorite,
            LocalDate date
    ) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidPage"
            );
        }

        if (category != null && unsorted) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.categoryFilterConflict"
            );
        }

        Player owner = findUser(username);

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        Page<Video> videos = videoRepository.findLibraryVideos(
                owner.getId(),
                VideoStatus.READY,
                category,
                unsorted,
                favorite,
                date == null ? null : date.atStartOfDay(),
                date == null ? null : date.plusDays(1).atStartOfDay(),
                pageable
        );

        List<Long> videoIds = videos.getContent()
                .stream()
                .map(Video::getId)
                .toList();

        Map<Long, List<CategoryResponse>> categoryMap =
                videoCategoryQueryService.getCategoryMap(videoIds);

        Page<VideoSummaryResponse> result = videos.map(
                video -> toVideoSummary(
                        video,
                        categoryMap.getOrDefault(
                                video.getId(),
                                List.of()
                        ),
                        true
                )
        );

        return VideoPageResponse.from(result);
    }

    @Transactional
    public void deleteVideo(String username, Long videoId) {

        Player owner = findUser(username);

        Video video = videoRepository
                .findOwnedVideoForUpdate(videoId, owner.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        videoAccessGrantRepository.deleteAllByVideo_Id(videoId);
        profileVideoRepository.deleteAllByVideo_Id(videoId);

        if (video.getThumbnailKey() != null) {
            s3Service.deleteObject(video.getThumbnailKey());
        }

        s3Service.deleteObject(video.getStorageKey());

        videoRepository.delete(video);
    }


    @Transactional
    public void uploadThumbnail(
            String username,
            Long videoId,
            MultipartFile file
    ) {

        Player owner = playerRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED
                ));

        Video video = videoRepository
                .findByIdAndOwner_Id(videoId, owner.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        if (file.isEmpty() || file.getSize() > 512 * 1024) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidThumbnailSize"
            );
        }

        try {

            byte[] bytes = file.getBytes();

            validateThumbnail(bytes);

            String thumbnailKey = "thumbnails/"
                    + owner.getId()
                    + "/"
                    + videoId
                    + ".jpg";

            s3Service.uploadThumbnail(thumbnailKey, bytes);

            video.changeThumbnailKey(thumbnailKey);

        } catch (IOException e) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidThumbnail",
                    e
            );
        }
    }

    private void validateThumbnail(byte[] bytes) throws IOException {

        try (ImageInputStream input = ImageIO.createImageInputStream(
                new ByteArrayInputStream(bytes)
        )) {

            if (input == null) {
                throw new IOException("Invalid image");
            }

            var readers = ImageIO.getImageReaders(input);

            if (!readers.hasNext()) {
                throw new IOException("Invalid image");
            }

            ImageReader reader = readers.next();

            try {

                reader.setInput(input);

                if (!"JPEG".equalsIgnoreCase(reader.getFormatName())) {
                    throw new IOException("JPEG required");
                }

                if (reader.getWidth(0) > 480
                        || reader.getHeight(0) > 480) {

                    throw new IOException("Image is too large");
                }

                reader.read(0);

            } finally {
                reader.dispose();
            }
        }
    }

    private Video findEditableVideo(
            String username,
            Long videoId
    ) {

        Video video = findOwnedVideoForUpdate(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notEditable"
            );
        }

        return video;
    }

    private String normalizeMetadataMemo(String memo) {

        if (memo == null) {
            return null;
        }

        String normalized = memo.strip();

        return normalized.isEmpty() ? null : normalized;
    }

    @Transactional
    public void updateMetadata(
            String username,
            Long videoId,
            VideoMetadataUpdateRequest request
    ) {

        Video video = findEditableVideo(username, videoId);

        video.changeCategories(
                resolveCategories(video, request.categoryIds())
        );

        video.changeMemo(normalizeMetadataMemo(request.memo()));
        video.changeCapturedAt(request.capturedAt());
    }

    @Transactional
    public void updateCategories(
            String username,
            Long videoId,
            VideoCategoryUpdateRequest request
    ) {

        Video video = findEditableVideo(username, videoId);

        video.changeCategories(
                resolveCategories(video, request.categoryIds())
        );
    }

    @Transactional
    public void updateCapturedAt(
            String username,
            Long videoId,
            VideoCapturedAtUpdateRequest request
    ) {

        Video video = findEditableVideo(username, videoId);

        video.changeCapturedAt(request.capturedAt());
    }

    @Transactional
    public void updateMemo(
            String username,
            Long videoId,
            VideoMemoUpdateRequest request
    ) {

        Video video = findEditableVideo(username, videoId);

        video.changeMemo(normalizeMetadataMemo(request.memo()));
    }

    @Transactional
    public void updateFavorite(
            String username,
            Long videoId,
            VideoFavoriteUpdateRequest request
    ) {

        Video video = findOwnedVideoForUpdate(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notEditable"
            );
        }

        video.changeFavorite(request.favorite());
    }

    private VideoSummaryResponse toVideoSummary(
            Video video,
            List<CategoryResponse> categories,
            boolean ownedByMe
    ) {

        String thumbnailUrl = video.getThumbnailKey() == null
                ? null
                : s3Service.presignOptionalImage(
                video.getThumbnailKey()
        );

        return VideoSummaryResponse.from(
                video,
                thumbnailUrl,
                categories,
                ownedByMe
        );
    }


    private List<Category> resolveCategories(
            Video video,
            List<Long> categoryIds
    ) {

        Set<Long> requestedIds = new HashSet<>(categoryIds);

        if (categoryIds.size() > 3) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.categoryLimitExceeded"
            );
        }

        if (requestedIds.size() != categoryIds.size()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.duplicateCategories"
            );
        }

        if (requestedIds.isEmpty()) {
            return List.of();
        }

        List<Category> categories =
                categoryRepository.findAllWithParentByIds(
                        requestedIds
                );

        if (categories.size() != requestedIds.size()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.categoryNotFound"
            );
        }

        Set<Long> existingIds = video.getCategoryLinks()
                .stream()
                .map(link -> link.getCategory().getId())
                .collect(Collectors.toSet());

        for (Category category : categories) {

            boolean available = category.isActive()
                    && (category.getParent() == null
                    || category.getParent().isActive());

            if (!available
                    && !existingIds.contains(category.getId())) {

                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "error.video.categoryUnavailable"
                );
            }
        }

        Map<Long, Category> categoryMap = categories.stream()
                .collect(Collectors.toMap(
                        Category::getId,
                        category -> category
                ));

        return categoryIds.stream()
                .map(categoryMap::get)
                .toList();
    }

    @Transactional(readOnly = true)
    public VideoNavigationResponse getNavigation(
            String username,
            Long videoId,
            String category,
            boolean unsorted,
            boolean favorite
    ) {
        return getNavigation(
                username, videoId,
                category, unsorted, favorite, null
        );
    }

    public VideoNavigationResponse getNavigation(
            String username,
            Long videoId,
            String category,
            boolean unsorted,
            boolean favorite,
            LocalDate date
    ) {

        if (category != null && unsorted) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidFilter"
            );
        }

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        PageRequest previousPage = PageRequest.of(
                0,
                1,
                Sort.by(
                        Sort.Order.asc("createdAt"),
                        Sort.Order.asc("id")
                )
        );

        PageRequest nextPage = PageRequest.of(
                0,
                1,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        Long previousId = videoRepository.findNavigationVideoIds(
                video.getOwner().getId(),
                VideoStatus.READY,
                category,
                unsorted,
                favorite,
                date == null ? null : date.atStartOfDay(),
                date == null ? null : date.plusDays(1).atStartOfDay(),
                video.getCreatedAt(),
                video.getId(),
                true,
                previousPage
        ).stream().findFirst().orElse(null);

        Long nextId = videoRepository.findNavigationVideoIds(
                video.getOwner().getId(),
                VideoStatus.READY,
                category,
                unsorted,
                favorite,
                date == null ? null : date.atStartOfDay(),
                date == null ? null : date.plusDays(1).atStartOfDay(),
                video.getCreatedAt(),
                video.getId(),
                false,
                nextPage
        ).stream().findFirst().orElse(null);

        return new VideoNavigationResponse(
                previousId,
                nextId
        );
    }

    public VideoSharingResponse getSharing(
            String username,
            Long videoId
    ) {

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        List<Long> recipientIds = videoAccessGrantRepository
                .findAllByVideo_Id(videoId)
                .stream()
                .map(grant -> grant.getRecipient().getId())
                .sorted()
                .toList();

        return new VideoSharingResponse(
                recipientIds
        );
    }

    private Video findOwnedVideoForUpdate(
            String username,
            Long videoId
    ) {
        Player player = findUser(username);

        return videoRepository
                .findOwnedVideoForUpdate(videoId, player.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));
    }


    private Video findAccessibleVideo(
            Long playerId,
            Long videoId
    ) {

        return videoRepository
                .findAccessibleVideo(
                        videoId,
                        playerId
                )
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));
    }

    public VideoPageResponse getSharedVideos(
            String username,
            int page,
            int size
    ) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidPage"
            );
        }

        Player player = findUser(username);

        PageRequest pageable = PageRequest.of(
                page,
                size,
                Sort.by(
                        Sort.Order.desc("createdAt"),
                        Sort.Order.desc("id")
                )
        );

        Page<Video> videos =
                videoRepository.findSharedVideos(
                        player.getId(),
                        VideoStatus.READY,
                        pageable
                );

        List<Long> videoIds = videos.getContent()
                .stream()
                .map(Video::getId)
                .toList();

        Map<Long, List<CategoryResponse>> categoryMap =
                videoCategoryQueryService.getCategoryMap(videoIds);

        Page<VideoSummaryResponse> result = videos.map(
                video -> toVideoSummary(
                        video,
                        categoryMap.getOrDefault(
                                video.getId(),
                                List.of()
                        ),
                        false
                )
        );

        return VideoPageResponse.from(result);
    }

    public VideoCalendarResponse getCalendar(
            String username,
            YearMonth month,
            String category,
            boolean unsorted,
            boolean favorite
    ) {

        if (category != null && unsorted) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.categoryFilterConflict"
            );
        }

        Player owner = findUser(username);

        List<VideoCalendarResponse.Day> days =
                videoRepository.findCalendarCounts(
                        owner.getId(),
                        VideoStatus.READY,
                        category,
                        unsorted,
                        favorite,
                        month.atDay(1).atStartOfDay(),
                        month.plusMonths(1).atDay(1).atStartOfDay()
                ).stream()
                .map(row -> new VideoCalendarResponse.Day(
                        (LocalDate) row[0],
                        ((Number) row[1]).longValue()
                ))
                .toList();

        return new VideoCalendarResponse(
                month.toString(),
                days
        );
    }


    public LocalDate getLatestLibraryDate(String username) {

        Player owner = findUser(username);

        return videoRepository.findLatestLibraryDate(
                        owner.getId(),
                        VideoStatus.READY
                )
                .map(value -> value.toLocalDate())
                .orElse(null);
    }

}
