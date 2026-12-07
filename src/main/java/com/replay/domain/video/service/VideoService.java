package com.replay.domain.video.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.entity.Category;
import com.replay.domain.category.repository.CategoryRepository;
import com.replay.domain.category.service.CategoryNameTranslator;
import com.replay.domain.connection.entity.ConnectionStatus;
import com.replay.domain.connection.entity.UserConnection;
import com.replay.domain.connection.repository.UserConnectionRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.video.dto.*;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoAccessGrant;
import com.replay.domain.video.entity.VideoStatus;
import com.replay.domain.video.entity.VideoVisibility;
import com.replay.domain.video.repository.VideoAccessGrantRepository;
import com.replay.domain.video.repository.VideoCategoryLinkRepository;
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
import org.springframework.transaction.annotation.Isolation;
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
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VideoService {

    private final VideoRepository videoRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final VideoCategoryLinkRepository videoCategoryLinkRepository;
    private final S3Service s3Service;
    private final CategoryNameTranslator categoryNameTranslator;
    private final VideoAccessGrantRepository videoAccessGrantRepository;
    private final UserConnectionRepository userConnectionRepository;

    @Transactional
    public VideoUploadInitResponse initUpload(
            String username,
            VideoUploadInitRequest request
    ) {
        User owner = findUser(username);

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

        video.changeCapturedAt(request.capturedAt());

        video.markReady(request.durationMs(), null);
    }


    public VideoSummaryResponse getVideo(
            String username,
            Long videoId
    ) {

        User user = findUser(username);

        Video video = findAccessibleVideo(
                user.getId(),
                videoId
        );

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }

        boolean ownedByMe = video.getOwner().getId()
                .equals(user.getId());

        Map<Long, List<CategoryResponse>> categoryMap =
                getCategoryMap(List.of(videoId));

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

        User user = findUser(username);

        Video video = findAccessibleVideo(
                user.getId(),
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

    private User findUser(String username) {
        return userRepository.findByUsername(username)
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
        User user = findUser(username);

        return videoRepository
                .findByIdAndOwner_Id(videoId, user.getId())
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

        User owner = findUser(username);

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
                pageable
        );

        List<Long> videoIds = videos.getContent()
                .stream()
                .map(Video::getId)
                .toList();

        Map<Long, List<CategoryResponse>> categoryMap =
                getCategoryMap(videoIds);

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

        User owner = findUser(username);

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

        User owner = userRepository.findByUsername(username)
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

    @Transactional
    public void updateMetadata(
            String username,
            Long videoId,
            VideoMetadataUpdateRequest request
    ) {

        Video video = findOwnedVideoForUpdate(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notEditable"
            );
        }

        String memo = request.memo();

        if (memo != null) {
            memo = memo.strip();

            if (memo.isEmpty()) {
                memo = null;
            }
        }

        List<Category> categories = resolveCategories(
                video,
                request.categoryIds()
        );

        video.changeCategories(categories);
        video.changeMemo(memo);
        video.changeCapturedAt(request.capturedAt());
        video.changeTitle(request.title());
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

    private Map<Long, List<CategoryResponse>> getCategoryMap(
            List<Long> videoIds
    ) {

        if (videoIds.isEmpty()) {
            return Map.of();
        }

        return videoCategoryLinkRepository
                .findCategoryRowsByVideoIds(videoIds)
                .stream()
                .collect(Collectors.groupingBy(
                        VideoCategoryRow::videoId,
                        Collectors.mapping(
                                row -> categoryNameTranslator.translate(
                                        row.toCategoryResponse()
                                ),
                                Collectors.toList()
                        )
                ));
    }

    private VideoSummaryResponse toVideoSummary(
            Video video,
            List<CategoryResponse> categories,
            boolean ownedByMe
    ) {

        String thumbnailUrl = video.getThumbnailKey() == null
                ? null
                : s3Service.presignPlayback(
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

        return categories;
    }

    @Transactional(readOnly = true)
    public VideoNavigationResponse getNavigation(
            String username,
            Long videoId,
            String category,
            boolean unsorted,
            boolean favorite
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateSharing(
            String username,
            Long videoId,
            VideoSharingUpdateRequest request
    ) {

        User owner = findUser(username);

        Video video = videoRepository
                .findOwnedVideoForUpdate(videoId, owner.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));

        if (video.getStatus() != VideoStatus.READY) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notEditable"
            );
        }

        Set<Long> connectionIds =
                new TreeSet<>(request.connectionIds());

        if (request.visibility() == VideoVisibility.PUBLIC
                && !connectionIds.isEmpty()) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.video.invalidSharing"
            );
        }

        List<VideoAccessGrant> grants = new ArrayList<>();

        for (Long connectionId : connectionIds) {

            UserConnection connection =
                    userConnectionRepository
                            .findByIdForUpdate(connectionId)
                            .orElseThrow(() -> new ApiException(
                                    HttpStatus.NOT_FOUND,
                                    "error.connection.notFound"
                            ));

            if (!connection.isActive()
                    || !connection.getStudent().getId()
                    .equals(owner.getId())) {

                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.notFound"
                );
            }

            grants.add(new VideoAccessGrant(video, connection));
        }

        videoAccessGrantRepository.deleteAllByVideo_Id(videoId);

        video.changeVisibility(request.visibility());

        videoAccessGrantRepository.saveAll(grants);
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

        List<Long> connectionIds = videoAccessGrantRepository
                .findAllByVideo_Id(videoId)
                .stream()
                .map(grant -> grant.getConnection().getId())
                .sorted()
                .toList();

        return new VideoSharingResponse(
                video.getVisibility(),
                connectionIds
        );
    }

    private Video findOwnedVideoForUpdate(
            String username,
            Long videoId
    ) {
        User user = findUser(username);

        return videoRepository
                .findOwnedVideoForUpdate(videoId, user.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));
    }


    private Video findAccessibleVideo(
            Long userId,
            Long videoId
    ) {

        return videoRepository
                .findAccessibleVideo(
                        videoId,
                        userId,
                        VideoVisibility.PUBLIC,
                        ConnectionStatus.ACTIVE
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

        User user = findUser(username);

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
                        user.getId(),
                        VideoStatus.READY,
                        ConnectionStatus.ACTIVE,
                        pageable
                );

        List<Long> videoIds = videos.getContent()
                .stream()
                .map(Video::getId)
                .toList();

        Map<Long, List<CategoryResponse>> categoryMap =
                getCategoryMap(videoIds);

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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VideoBulkSharingResponse bulkShare(
            String username,
            VideoBulkSharingRequest request
    ) {

        User owner = findUser(username);

        List<Long> videoIds = request.videoIds()
                .stream()
                .distinct()
                .sorted()
                .toList();

        List<Long> connectionIds = request.connectionIds()
                .stream()
                .distinct()
                .sorted()
                .toList();

        List<Video> videos =
                videoRepository.findOwnedVideosForUpdate(
                        videoIds,
                        owner.getId()
                );

        if (videos.size() != videoIds.size()) {

            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "error.video.notFound"
            );
        }

        for (Video video : videos) {

            if (video.getStatus() != VideoStatus.READY) {

                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.video.notEditable"
                );
            }
        }

        List<UserConnection> connections =
                userConnectionRepository
                        .findActiveConnectionsForUpdate(
                                connectionIds,
                                owner.getId(),
                                ConnectionStatus.ACTIVE
                        );

        if (connections.size() != connectionIds.size()) {

            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "error.connection.notFound"
            );
        }

        List<Video> privateVideos = videos.stream()
                .filter(video ->
                        video.getVisibility()
                                == VideoVisibility.PRIVATE
                )
                .toList();

        int skippedPublicCount =
                videos.size() - privateVideos.size();

        if (privateVideos.isEmpty()) {

            return new VideoBulkSharingResponse(
                    videos.size(),
                    skippedPublicCount,
                    0
            );
        }

        List<Long> privateVideoIds = privateVideos.stream()
                .map(Video::getId)
                .toList();

        record GrantKey(Long videoId, Long connectionId) {}

        Set<GrantKey> existingGrants =
                videoAccessGrantRepository
                        .findExistingGrantIds(
                                privateVideoIds,
                                connectionIds
                        )
                        .stream()
                        .map(grant -> new GrantKey(
                                grant.getVideoId(),
                                grant.getConnectionId()
                        ))
                        .collect(Collectors.toSet());

        List<VideoAccessGrant> newGrants =
                new ArrayList<>();

        for (Video video : privateVideos) {

            for (UserConnection connection : connections) {

                GrantKey key = new GrantKey(
                        video.getId(),
                        connection.getId()
                );

                if (existingGrants.add(key)) {

                    newGrants.add(
                            new VideoAccessGrant(
                                    video,
                                    connection
                            )
                    );
                }
            }
        }

        if (!newGrants.isEmpty()) {
            videoAccessGrantRepository.saveAll(newGrants);
        }

        return new VideoBulkSharingResponse(
                videos.size(),
                skippedPublicCount,
                newGrants.size()
        );
    }

}