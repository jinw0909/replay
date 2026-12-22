package com.replay.domain.user.service;

import com.replay.domain.user.dto.PublicProfileResponse;
import com.replay.domain.user.dto.UserSearchResponse;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserProfile;
import com.replay.domain.user.repository.UserRepository;
import com.replay.domain.user.repository.UserProfileRepository;
import com.replay.global.exception.ApiException;
import com.replay.infra.storage.s3.S3Service;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicProfileService {

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final S3Service s3Service;

    public List<UserSearchResponse> searchUsers(
            String currentUsername,
            String keyword
    ) {

        User currentUser = findEnabledUser(currentUsername);

        String query = keyword == null
                ? ""
                : keyword.trim();

        if (query.length() < 2 || query.length() > 50) {
            return List.of();
        }

        List<User> users = userRepository
                .findTop20ByUsernameStartingWithIgnoreCaseAndEnabledTrueAndIdNotOrderByUsernameAsc(
                        query,
                        currentUser.getId()
                );

        if (users.isEmpty()) {
            return List.of();
        }

        List<Long> userIds = users.stream()
                .map(User::getId)
                .toList();

        Map<Long, String> imageUrls = new HashMap<>();

        userProfileRepository.findAllById(userIds)
                .forEach(profile -> {

                    String imageUrl = getImageUrl(profile);

                    if (imageUrl != null) {
                        imageUrls.put(
                                profile.getUserId(),
                                imageUrl
                        );
                    }
                });

        return users.stream()
                .map(user -> new UserSearchResponse(
                        user.getId(),
                        user.getUsername(),
                        user.getNickname(),
                        imageUrls.get(user.getId())
                ))
                .toList();
    }

    public PublicProfileResponse getProfile(
            String currentUsername,
            String username
    ) {

        findEnabledUser(currentUsername);

        User user = findEnabledUser(username);

        UserProfile profile = userProfileRepository
                .findById(user.getId())
                .orElse(null);

        return PublicProfileResponse.from(
                user,
                profile,
                getImageUrl(profile)
        );
    }

    private String getImageUrl(UserProfile profile) {

        if (profile == null
                || profile.getProfileImageKey() == null) {
            return null;
        }

        return s3Service.presignOptionalImage(
                profile.getProfileImageKey()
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
}
