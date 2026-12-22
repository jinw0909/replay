package com.replay.domain.user.service;

import com.replay.domain.user.dto.ProfileSectionUpdateRequests;
import com.replay.domain.user.dto.PlayPreferences;
import com.replay.domain.user.dto.UserProfileResponse;
import com.replay.domain.user.dto.UserProfileUpdateRequest;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserProfile;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.domain.user.repository.UserRepository;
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
public class UserProfileService {

    private final UserRepository userRepository;

    private final UserProfileRepository userProfileRepository;

    private final S3Service s3Service;

    private final ProfileImageProcessor profileImageProcessor;

    public UserProfileResponse getProfile(String username) {

        User user = findUser(username);

        UserProfile profile = userProfileRepository
                .findById(user.getId())
                .orElse(null);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateBasic(
            String username,
            ProfileSectionUpdateRequests.Basic request
    ) {
        User user = findUserForUpdate(username);

        user.changeNickname(request.nickname().trim());

        UserProfile profile = userProfileRepository
                .findById(user.getId())
                .orElse(null);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateMatching(
            String username,
            ProfileSectionUpdateRequests.Matching request
    ) {
        User user = findUserForUpdate(username);
        UserProfile profile = findOrCreateProfile(user);

        updatePlayPreferences(profile, request.playPreferences());

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateTennisDetails(
            String username,
            ProfileSectionUpdateRequests.TennisDetails request
    ) {
        User user = findUserForUpdate(username);
        UserProfile profile = findOrCreateProfile(user);

        profile.updateTennisDetails(
                request.tennisStartedAt(),
                request.dominantHand(),
                request.forehandGrip(),
                request.backhandType(),
                normalize(request.playStyle()),
                profile.isTennisDetailsPublic()
        );

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateBio(
            String username,
            ProfileSectionUpdateRequests.Bio request
    ) {
        User user = findUserForUpdate(username);
        UserProfile profile = findOrCreateProfile(user);

        profile.updateBio(normalize(request.bio()));

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateTennisDetailsVisibility(
            String username,
            ProfileSectionUpdateRequests.Visibility request
    ) {
        User user = findUserForUpdate(username);
        UserProfile profile = findOrCreateProfile(user);

        profile.changeTennisDetailsPublic(
                request.tennisDetailsPublic()
        );

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse updateProfile(
            String username,
            UserProfileUpdateRequest request
    ) {

        User user = findUserForUpdate(username);

        UserProfile profile = findOrCreateProfile(user);

        updatePlayPreferences(
                profile,
                request.playPreferences()
        );

        user.changeNickname(request.nickname().trim());

        profile.update(
                request.tennisStartedAt(),
                request.dominantHand(),
                request.forehandGrip(),
                request.backhandType(),
                normalize(request.playStyle()),
                normalize(request.bio())
        );

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse uploadProfileImage(
            String username,
            MultipartFile file
    ) {

        byte[] bytes = profileImageProcessor.process(file);

        User user = findUserForUpdate(username);

        UserProfile profile = findOrCreateProfile(user);

        String previousKey = profile.getProfileImageKey();

        String newKey = "profiles/"
                + user.getId() + "/"
                + UUID.randomUUID() + ".jpg";

        registerImageCleanup(previousKey, newKey);

        s3Service.uploadJpeg(newKey, bytes);

        profile.changeProfileImageKey(newKey);

        userProfileRepository.save(profile);

        return toResponse(user, profile);
    }

    @Transactional
    public UserProfileResponse deleteProfileImage(
            String username
    ) {

        User user = findUserForUpdate(username);

        UserProfile profile = userProfileRepository
                .findById(user.getId())
                .orElse(null);

        if (profile == null) {
            return toResponse(user, null);
        }

        String previousKey = profile.getProfileImageKey();

        profile.changeProfileImageKey(null);

        registerImageCleanup(previousKey, null);

        return toResponse(user, profile);
    }

    private UserProfileResponse toResponse(
            User user,
            UserProfile profile
    ) {

        String imageUrl = null;

        if (profile != null
                && profile.getProfileImageKey() != null) {

            imageUrl = s3Service.presignOptionalImage(
                    profile.getProfileImageKey()
            );
        }

        return UserProfileResponse.from(
                user,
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

    private UserProfile findOrCreateProfile(User user) {

        return userProfileRepository
                .findById(user.getId())
                .orElseGet(() -> new UserProfile(user));
    }

    private User findUser(String username) {

        return userRepository.findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED
                        )
                );
    }

    private User findUserForUpdate(String username) {

        return userRepository.findByUsernameForUpdate(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED
                        )
                );
    }

    private void updatePlayPreferences(
            UserProfile profile,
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