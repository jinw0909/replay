package com.replay.domain.user.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.user.dto.ProfileVideoResponse;
import com.replay.domain.video.service.VideoCategoryQueryService;
import com.replay.domain.user.entity.ProfileVideo;
import com.replay.domain.user.entity.ProfileVideoCategory;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.ProfileVideoRepository;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import com.replay.domain.video.repository.VideoRepository;
import com.replay.global.exception.ApiException;
import com.replay.infra.storage.s3.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Comparator;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProfileVideoService {

    private static final int MAX_VIDEOS_PER_CATEGORY = 5;


    private final UserRepository userRepository;
    private final VideoRepository videoRepository;
    private final ProfileVideoRepository profileVideoRepository;
    private final S3Service s3Service;
    private final VideoCategoryQueryService videoCategoryQueryService;

    public List<ProfileVideoResponse> getMyVideos(
            String username
    ) {

        User user = findEnabledUser(username);

        return getVideos(user.getId(), true);
    }

    public List<ProfileVideoResponse> getPublicVideos(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        User user = findEnabledUser(username);

        return getVideos(user.getId(), false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addVideo(
            String username,
            Long videoId,
            ProfileVideoCategory category
    ) {

        User user = lockUser(username);

        Video video = lockOwnedVideo(user, videoId);

        requireReady(video);

        ProfileVideo existing = profileVideoRepository
                .findByUser_IdAndVideo_Id(user.getId(), videoId)
                .orElse(null);

        if (existing != null
                && existing.getCategory() == category) {

            return;
        }

        long categoryCount = profileVideoRepository
                .countByUser_IdAndCategory(
                        user.getId(),
                        category
                );

        if (categoryCount >= MAX_VIDEOS_PER_CATEGORY) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.profileVideo.limitExceeded"
            );
        }

        int displayOrder = profileVideoRepository
                .findMaxDisplayOrder(
                        user.getId(),
                        category
                ) + 1;

        if (existing != null) {

            existing.changeCategory(category, displayOrder);

            return;
        }

        boolean firstVideo = profileVideoRepository
                .countByUser_Id(user.getId()) == 0;

        profileVideoRepository.save(
                new ProfileVideo(
                        user,
                        video,
                        category,
                        firstVideo,
                        displayOrder
                )
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addVideos(
            String username,
            List<Long> videoIds,
            ProfileVideoCategory category
    ) {

        if (category == null
                || videoIds == null
                || videoIds.isEmpty()
                || videoIds.size() > MAX_VIDEOS_PER_CATEGORY
                || videoIds.stream().anyMatch(id -> id == null || id <= 0)
                || new HashSet<>(videoIds).size() != videoIds.size()) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.profileVideo.invalidRegistration"
            );
        }

        User user = lockUser(username);

        Map<Long, Video> lockedVideos = new HashMap<>();

        for (Long videoId : videoIds.stream().sorted().toList()) {

            Video video = lockOwnedVideo(user, videoId);

            requireReady(video);

            lockedVideos.put(videoId, video);
        }

        List<Video> additions = new ArrayList<>();

        for (Long videoId : videoIds) {

            ProfileVideo existing = profileVideoRepository
                    .findByUser_IdAndVideo_Id(user.getId(), videoId)
                    .orElse(null);

            if (existing != null) {

                if (existing.getCategory() == category) {
                    continue;
                }

                throw new ApiException(
                        HttpStatus.CONFLICT,
                        "error.profileVideo.alreadyRegistered"
                );
            }

            additions.add(lockedVideos.get(videoId));
        }

        if (additions.isEmpty()) return;

        long categoryCount = profileVideoRepository
                .countByUser_IdAndCategory(
                        user.getId(),
                        category
                );

        if (categoryCount + additions.size() > MAX_VIDEOS_PER_CATEGORY) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.profileVideo.limitExceeded"
            );
        }

        int displayOrder = profileVideoRepository
                .findMaxDisplayOrder(
                        user.getId(),
                        category
                ) + 1;

        boolean firstVideo = profileVideoRepository
                .countByUser_Id(user.getId()) == 0;

        List<ProfileVideo> registrations = new ArrayList<>();

        for (Video video : additions) {

            registrations.add(
                    new ProfileVideo(
                            user,
                            video,
                            category,
                            firstVideo,
                            displayOrder++
                    )
            );

            firstVideo = false;
        }

        profileVideoRepository.saveAll(registrations);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeVideo(String username, Long videoId) {

        User user = lockUser(username);

        lockOwnedVideo(user, videoId);

        profileVideoRepository
                .findByUser_IdAndVideo_Id(user.getId(), videoId)
                .ifPresent(profileVideoRepository::delete);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setRepresentative(
            String username,
            Long videoId
    ) {

        User user = lockUser(username);

        Video video = lockOwnedVideo(user, videoId);

        requireReady(video);

        ProfileVideo profileVideo =
                findProfileVideo(user.getId(), videoId);

        profileVideoRepository.clearOtherRepresentatives(
                user.getId(),
                videoId
        );

        profileVideo.changeRepresentative(true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void clearRepresentative(
            String username,
            Long videoId
    ) {

        User user = lockUser(username);

        lockOwnedVideo(user, videoId);

        ProfileVideo profileVideo =
                findProfileVideo(user.getId(), videoId);

        profileVideo.changeRepresentative(false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateOrder(
            String username,
            ProfileVideoCategory category,
            List<Long> videoIds
    ) {

        User user = lockUser(username);

        if (category == null
                || videoIds == null
                || videoIds.stream().anyMatch(id -> id == null)
                || new HashSet<>(videoIds).size() != videoIds.size()) {

            throw invalidOrder();
        }

        List<ProfileVideo> videos = profileVideoRepository
                .findAllByUser_IdAndCategoryAndVideo_StatusOrderByDisplayOrderAscIdAsc(
                        user.getId(),
                        category,
                        VideoStatus.READY
                )
                .stream()
                .filter(item -> item.getVideo()
                        .getOwner()
                        .getId()
                        .equals(user.getId()))
                .toList();

        Map<Long, ProfileVideo> videoMap = videos.stream()
                .collect(Collectors.toMap(
                        item -> item.getVideo().getId(),
                        Function.identity()
                ));

        if (videoIds.size() != videoMap.size()
                || !videoMap.keySet().containsAll(videoIds)) {

            throw invalidOrder();
        }

        for (int i = 0; i < videoIds.size(); i++) {

            videoMap.get(videoIds.get(i))
                    .changeDisplayOrder(i);
        }
    }

    private ApiException invalidOrder() {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "error.profileVideo.invalidOrder"
        );
    }

    public String getPlaybackUrl(
            String currentUsername,
            String username,
            Long videoId
    ) {

        findEnabledUser(currentUsername);

        User user = findEnabledUser(username);

        ProfileVideo profileVideo =
                findProfileVideo(user.getId(), videoId);

        Video video = profileVideo.getVideo();

        if (!video.getOwner().getId().equals(user.getId())
                || video.getStatus() != VideoStatus.READY) {

            throw profileVideoNotFound();
        }

        return s3Service.presignPlayback(
                video.getStorageKey()
        );
    }

    private List<ProfileVideoResponse> getVideos(
            Long userId,
            boolean includeJournalMetadata
    ) {

        List<ProfileVideo> videos = profileVideoRepository
                .findAllByUser_IdAndVideo_StatusOrderByDisplayOrderAscIdAsc(
                        userId,
                        VideoStatus.READY
                )
                .stream()
                .filter(profileVideo ->
                        profileVideo.getVideo()
                                .getOwner()
                                .getId()
                                .equals(userId)
                )
                .sorted(
                        Comparator.comparing(ProfileVideo::getCategory)
                                .thenComparingInt(ProfileVideo::getDisplayOrder)
                                .thenComparing(ProfileVideo::getId)
                )
                .toList();

        List<Long> videoIds = videos.stream()
                .map(item -> item.getVideo().getId())
                .toList();

        Map<Long, List<CategoryResponse>> categoryMap =
                includeJournalMetadata
                        ? videoCategoryQueryService.getCategoryMap(videoIds)
                        : Map.of();

        return videos.stream()
                .map(item -> toResponse(
                        item,
                        includeJournalMetadata,
                        categoryMap.getOrDefault(
                                item.getVideo().getId(),
                                List.of()
                        )
                ))
                .toList();
    }

    private ProfileVideoResponse toResponse(
            ProfileVideo profileVideo,
            boolean includeMemo,
            List<CategoryResponse> categories
    ) {

        String key = profileVideo.getVideo().getThumbnailKey();

        String thumbnailUrl = key == null
                ? null
                : s3Service.presignOptionalImage(key);

        return ProfileVideoResponse.from(
                profileVideo,
                thumbnailUrl,
                includeMemo,
                categories
        );
    }

    private User findEnabledUser(String username) {

        return userRepository.findByUsername(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.user.notFound"
                ));
    }

    private User lockUser(String username) {

        return userRepository.findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.user.notFound"
                ));
    }

    private Video lockOwnedVideo(User user, Long videoId) {

        return videoRepository
                .findOwnedVideoForUpdate(videoId, user.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));
    }

    private ProfileVideo findProfileVideo(
            Long userId,
            Long videoId
    ) {

        return profileVideoRepository
                .findByUser_IdAndVideo_Id(userId, videoId)
                .orElseThrow(this::profileVideoNotFound);
    }

    private void requireReady(Video video) {

        if (video.getStatus() != VideoStatus.READY) {

            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.video.notReady"
            );
        }
    }

    private ApiException profileVideoNotFound() {

        return new ApiException(
                HttpStatus.NOT_FOUND,
                "error.profileVideo.notFound"
        );
    }
}
