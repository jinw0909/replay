package com.replay.domain.player.service;

import com.replay.domain.player.dto.ProfileSectionUpdateRequests;
import com.replay.domain.player.dto.PlayPreferences;
import com.replay.domain.player.dto.PlayerProfileResponse;
import com.replay.domain.player.dto.PlayerProfileUpdateRequest;
import com.replay.domain.player.entity.Player;
import com.replay.domain.player.entity.PlayerProfile;
import com.replay.domain.player.repository.PlayerProfileRepository;
import com.replay.domain.player.repository.PlayerRepository;
import com.replay.global.exception.ApiException;
import com.replay.infra.storage.s3.S3Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlayerProfileService {

    private final PlayerRepository playerRepository;

    private final PlayerProfileRepository playerProfileRepository;

    private final S3Service s3Service;

    private final ProfileImageProcessor profileImageProcessor;

    public PlayerProfileResponse getProfile(String username) {

        Player player = findUser(username);

        PlayerProfile profile = playerProfileRepository
                .findById(player.getId())
                .orElse(null);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateBasic(
            String username,
            ProfileSectionUpdateRequests.Basic request
    ) {
        Player player = findUserForUpdate(username);

        player.changeNickname(request.nickname().trim());

        PlayerProfile profile = playerProfileRepository
                .findById(player.getId())
                .orElse(null);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateMatching(
            String username,
            ProfileSectionUpdateRequests.Matching request
    ) {
        Player player = findUserForUpdate(username);
        PlayerProfile profile = findOrCreateProfile(player);

        updatePlayPreferences(profile, request.playPreferences());

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateTennisDetails(
            String username,
            ProfileSectionUpdateRequests.TennisDetails request
    ) {
        Player player = findUserForUpdate(username);
        PlayerProfile profile = findOrCreateProfile(player);

        profile.updateTennisDetails(
                request.tennisStartedAt(),
                request.dominantHand(),
                request.forehandGrip(),
                request.backhandType(),
                normalize(request.playStyle()),
                profile.isTennisDetailsPublic()
        );

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateBio(
            String username,
            ProfileSectionUpdateRequests.Bio request
    ) {
        Player player = findUserForUpdate(username);
        PlayerProfile profile = findOrCreateProfile(player);

        profile.updateBio(normalize(request.bio()));

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateTennisDetailsVisibility(
            String username,
            ProfileSectionUpdateRequests.Visibility request
    ) {
        Player player = findUserForUpdate(username);
        PlayerProfile profile = findOrCreateProfile(player);

        profile.changeTennisDetailsPublic(
                request.tennisDetailsPublic()
        );

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse updateProfile(
            String username,
            PlayerProfileUpdateRequest request
    ) {

        Player player = findUserForUpdate(username);

        PlayerProfile profile = findOrCreateProfile(player);

        updatePlayPreferences(
                profile,
                request.playPreferences()
        );

        player.changeNickname(request.nickname().trim());

        profile.update(
                request.tennisStartedAt(),
                request.dominantHand(),
                request.forehandGrip(),
                request.backhandType(),
                normalize(request.playStyle()),
                normalize(request.bio())
        );

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse uploadProfileImage(
            String username,
            MultipartFile file
    ) {

        byte[] bytes = profileImageProcessor.process(file);

        Player player = findUserForUpdate(username);

        PlayerProfile profile = findOrCreateProfile(player);

        String previousKey = profile.getProfileImageKey();

        String newKey = "profiles/"
                + player.getId() + "/"
                + UUID.randomUUID() + ".jpg";

        registerImageCleanup(previousKey, newKey);

        s3Service.uploadJpeg(newKey, bytes);

        profile.changeProfileImageKey(newKey);

        playerProfileRepository.save(profile);

        return toResponse(player, profile);
    }

    @Transactional
    public PlayerProfileResponse deleteProfileImage(
            String username
    ) {

        Player player = findUserForUpdate(username);

        PlayerProfile profile = playerProfileRepository
                .findById(player.getId())
                .orElse(null);

        if (profile == null) {
            return toResponse(player, null);
        }

        String previousKey = profile.getProfileImageKey();

        profile.changeProfileImageKey(null);

        registerImageCleanup(previousKey, null);

        return toResponse(player, profile);
    }

    private PlayerProfileResponse toResponse(
            Player player,
            PlayerProfile profile
    ) {

        String imageUrl = null;

        if (profile != null
                && profile.getProfileImageKey() != null) {

            imageUrl = s3Service.presignOptionalImage(
                    profile.getProfileImageKey()
            );
        }

        return PlayerProfileResponse.from(
                player,
                profile,
                imageUrl
        );
    }

    private void registerImageCleanup(
            String previousKey,
            String newKey
    ) {

        TransactionSynchronizationManager
                .registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCommit() {

                                deleteQuietly(previousKey);
                            }

                            @Override
                            public void afterCompletion(int status) {

                                if (status == STATUS_ROLLED_BACK) {

                                    deleteQuietly(newKey);
                                }
                            }
                        }
                );
    }

    private void deleteQuietly(String key) {

        if (key == null) return;

        try {

            s3Service.deleteObject(key);

        } catch (Exception e) {

            log.warn(
                    "Failed to delete profile image: {}",
                    key,
                    e
            );
        }
    }

    private PlayerProfile findOrCreateProfile(Player player) {

        return playerProfileRepository
                .findById(player.getId())
                .orElseGet(() -> new PlayerProfile(player));
    }

    private Player findUser(String username) {

        return playerRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED
                        )
                );
    }

    private Player findUserForUpdate(String username) {

        return playerRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED
                        )
                );
    }

    private void updatePlayPreferences(
            PlayerProfile profile,
            PlayPreferences preferences
    ) {

        if (preferences == null) return;

        var formats = preferences.preferredPlayFormats();
        var slots = preferences.preferredTimeSlots();
        var purposes = preferences.playPurposes();

        if (formats == null
                || slots == null
                || purposes == null
                || formats.stream().anyMatch(Objects::isNull)
                || slots.stream().anyMatch(Objects::isNull)
                || purposes.stream().anyMatch(Objects::isNull)
                || formats.size() > 2
                || slots.size() > 6
                || purposes.size() > 6) {

            throw invalidPlayPreferences();
        }

        var formatSet = new HashSet<>(formats);
        var slotSet = new HashSet<>(slots);
        var purposeSet = new HashSet<>(purposes);

        if (formatSet.size() != formats.size()
                || slotSet.size() != slots.size()
                || purposeSet.size() != purposes.size()) {

            throw invalidPlayPreferences();
        }

        profile.updatePlayPreferences(
                formats,
                slots,
                purposes
        );
    }

    private ApiException invalidPlayPreferences() {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "error.profile.invalidPlayPreferences"
        );
    }

    private String normalize(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}