package com.replay.domain.video.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.entity.Category;
import com.replay.domain.category.repository.CategoryRepository;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.video.dto.*;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import com.replay.domain.video.repository.VideoCategoryLinkRepository;
import com.replay.domain.video.repository.VideoRepository;
import com.replay.infra.storage.s3.S3Service;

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
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "이미 등록된 영상입니다."
                );
            }

            if (video.getSizeBytes() != request.sizeBytes()
                    || !video.getContentType()
                    .equals(request.contentType())) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "기존 업로드 정보와 일치하지 않습니다."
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
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "영상 등록 정보가 충돌했습니다."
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
        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() == VideoStatus.READY) {
            return;
        }

        if (video.getStatus() != VideoStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "업로드할 수 없는 상태입니다."
            );
        }

        HeadObjectResponse metadata;

        try {
            metadata = s3Service.getObjectMetadata(
                    video.getStorageKey()
            );
        } catch (S3Exception e) {
            if (e.statusCode() == 404 || e.statusCode() == 403) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "업로드된 파일을 확인할 수 없습니다."
                );
            }
            throw e;
        }

        if (metadata.contentLength() == null
                || metadata.contentLength() != video.getSizeBytes()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "파일 크기가 일치하지 않습니다."
            );
        }

        if (!Objects.equals(
                metadata.contentType(),
                video.getContentType()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "파일 형식이 일치하지 않습니다."
            );
        }

        String expectedChecksum =
                Base64.getEncoder().encodeToString(
                        HexFormat.of().parseHex(video.getSha256())
                );

        if (!expectedChecksum.equals(metadata.checksumSHA256())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "파일 체크섬이 일치하지 않습니다."
            );
        }

        video.changeCapturedAt(request.capturedAt());

        video.markReady(request.durationMs(), null);
    }


    public VideoSummaryResponse getVideo(
            String username,
            Long videoId
    ) {

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "아직 조회할 수 없는 영상입니다."
            );
        }

        Map<Long, List<CategoryResponse>> categoryMap =
                getCategoryMap(List.of(videoId));

        return toVideoSummary(
                video,
                categoryMap.getOrDefault(
                        videoId,
                        List.of()
                )
        );
    }

    public String getPlaybackUrl(
            String username,
            Long videoId
    ) {
        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "아직 재생할 수 없는 영상입니다."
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
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "영상을 찾을 수 없습니다."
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
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "잘못된 페이지 요청입니다."
            );
        }

        if (category != null && unsorted) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "카테고리와 미분류 조건을 함께 사용할 수 없습니다."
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
                        )
                )
        );

        return VideoPageResponse.from(result);
    }

    @Transactional
    public void deleteVideo(String username, Long videoId) {

        User owner = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED
                ));

        Video video = videoRepository
                .findByIdAndOwner_Id(videoId, owner.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Video not found"
                ));

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Video is not ready"
            );
        }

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
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Video not found"
                ));

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Video is not ready"
            );
        }

        if (file.isEmpty() || file.getSize() > 512 * 1024) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid thumbnail size"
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

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid thumbnail",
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

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "수정할 수 없는 영상입니다."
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
    }

    @Transactional
    public void updateFavorite(
            String username,
            Long videoId,
            VideoFavoriteUpdateRequest request
    ) {

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "수정할 수 없는 영상입니다."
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
                                VideoCategoryRow::toCategoryResponse,
                                Collectors.toList()
                        )
                ));
    }
    private VideoSummaryResponse toVideoSummary(
            Video video,
            List<CategoryResponse> categories
    ) {

        String thumbnailUrl = video.getThumbnailKey() == null
                ? null
                : s3Service.presignPlayback(
                video.getThumbnailKey()
        );

        return VideoSummaryResponse.from(
                video,
                thumbnailUrl,
                categories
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
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "존재하지 않는 카테고리가 포함되어 있습니다."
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

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "선택할 수 없는 카테고리입니다."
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
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "잘못된 필터 조건입니다."
            );
        }

        Video video = findOwnedVideo(username, videoId);

        if (video.getStatus() != VideoStatus.READY) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "아직 조회할 수 없는 영상입니다."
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

}