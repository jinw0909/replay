package com.replay.domain.player.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.player.dto.ProfileVideoResponse;
import com.replay.domain.player.entity.Player;
import com.replay.domain.video.service.VideoCategoryQueryService;
import com.replay.domain.player.entity.ProfileVideo;
import com.replay.domain.player.entity.ProfileVideoCategory;
import com.replay.domain.player.repository.ProfileVideoRepository;
import com.replay.domain.player.repository.PlayerRepository;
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


    private final PlayerRepository playerRepository;
    private final VideoRepository videoRepository;
    private final ProfileVideoRepository profileVideoRepository;
    private final S3Service s3Service;
    private final VideoCategoryQueryService videoCategoryQueryService;

    public List<ProfileVideoResponse> getMyVideos(
            String username
    ) {

        Player player = findEnabledUser(username);

        return getVideos(player.getId(), true);
    }

    public List<ProfileVideoResponse> getPublicVideos(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        Player player = findEnabledUser(username);

        return getVideos(player.getId(), false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addVideo(
            String username,
            Long videoId,
            ProfileVideoCategory category
    ) {

        Player player = lockPlayer(username);

        Video video = lockOwnedVideo(player, videoId);

        requireReady(video);

        ProfileVideo existing = profileVideoRepository
                .findByPlayer_IdAndVideo_Id(player.getId(), videoId)
                .orElse(null);

        if (existing != null
                && existing.getCategory() == category) {

            return;
        }

        long categoryCount = profileVideoRepository
                .countByPlayer_IdAndCategory(
                        player.getId(),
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
                        player.getId(),
                        category
                ) + 1;

        if (existing != null) {

            existing.changeCategory(category, displayOrder);

            return;
        }

        boolean firstVideo = profileVideoRepository
                .countByPlayer_Id(player.getId()) == 0;

        profileVideoRepository.save(
                new ProfileVideo(
                        player,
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

        Player player = lockPlayer(username);

        Map<Long, Video> lockedVideos = new HashMap<>();

        for (Long videoId : videoIds.stream().sorted().toList()) {

            Video video = lockOwnedVideo(player, videoId);

            requireReady(video);

            lockedVideos.put(videoId, video);
        }

        List<Video> additions = new ArrayList<>();

        for (Long videoId : videoIds) {

            ProfileVideo existing = profileVideoRepository
                    .findByPlayer_IdAndVideo_Id(player.getId(), videoId)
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
                .countByPlayer_IdAndCategory(
                        player.getId(),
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
                        player.getId(),
                        category
                ) + 1;

        boolean firstVideo = profileVideoRepository
                .countByPlayer_Id(player.getId()) == 0;

        List<ProfileVideo> registrations = new ArrayList<>();

        for (Video video : additions) {

            registrations.add(
                    new ProfileVideo(
                            player,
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

        Player player = lockPlayer(username);

        lockOwnedVideo(player, videoId);

        profileVideoRepository
                .findByPlayer_IdAndVideo_Id(player.getId(), videoId)
                .ifPresent(profileVideoRepository::delete);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void setRepresentative(
            String username,
            Long videoId
    ) {

        Player player = lockPlayer(username);

        Video video = lockOwnedVideo(player, videoId);

        requireReady(video);

        ProfileVideo profileVideo =
                findProfileVideo(player.getId(), videoId);

        profileVideoRepository.clearOtherRepresentatives(
                player.getId(),
                videoId
        );

        profileVideo.changeRepresentative(true);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void clearRepresentative(
            String username,
            Long videoId
    ) {

        Player player = lockPlayer(username);

        lockOwnedVideo(player, videoId);

        ProfileVideo profileVideo =
                findProfileVideo(player.getId(), videoId);

        profileVideo.changeRepresentative(false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateOrder(
            String username,
            ProfileVideoCategory category,
            List<Long> videoIds
    ) {

        Player player = lockPlayer(username);

        if (category == null
                || videoIds == null
                || videoIds.stream().anyMatch(id -> id == null)
                || new HashSet<>(videoIds).size() != videoIds.size()) {

            throw invalidOrder();
        }

        List<ProfileVideo> videos = profileVideoRepository
                .findAllByPlayer_IdAndCategoryAndVideo_StatusOrderByDisplayOrderAscIdAsc(
                        player.getId(),
                        category,
                        VideoStatus.READY
                )
                .stream()
                .filter(item -> item.getVideo()
                        .getOwner()
                        .getId()
                        .equals(player.getId()))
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

        Player player = findEnabledUser(username);

        ProfileVideo profileVideo =
                findProfileVideo(player.getId(), videoId);

        Video video = profileVideo.getVideo();

        if (!video.getOwner().getId().equals(player.getId())
                || video.getStatus() != VideoStatus.READY) {

            throw profileVideoNotFound();
        }

        return s3Service.presignPlayback(
                video.getStorageKey()
        );
    }

    private List<ProfileVideoResponse> getVideos(
            Long playerId,
            boolean includeJournalMetadata
    ) {

        List<ProfileVideo> videos = profileVideoRepository
                .findAllByPlayer_IdAndVideo_StatusOrderByDisplayOrderAscIdAsc(
                        playerId,
                        VideoStatus.READY
                )
                .stream()
                .filter(profileVideo ->
                        profileVideo.getVideo()
                                .getOwner()
                                .getId()
                                .equals(playerId)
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

    private Player findEnabledUser(String username) {

        return playerRepository.findByUsername(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.player.notFound"
                ));
    }

    private Player lockPlayer(String username) {

        return playerRepository.findByUsernameForUpdate(username)
                .filter(Player::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.player.notFound"
                ));
    }

    private Video lockOwnedVideo(Player player, Long videoId) {

        return videoRepository
                .findOwnedVideoForUpdate(videoId, player.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "error.video.notFound"
                ));
    }

    private ProfileVideo findProfileVideo(
            Long playerId,
            Long videoId
    ) {

        return profileVideoRepository
                .findByPlayer_IdAndVideo_Id(playerId, videoId)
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
