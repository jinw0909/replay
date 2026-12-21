package com.replay.domain.user.dto;

import com.replay.domain.user.entity.*;

import java.time.LocalDate;

public record UserProfileResponse(

        Long userId,
        String username,
        String nickname,
        UserRole role,

        boolean tennisDetailsPublic,
        LocalDate tennisStartedAt,
        DominantHand dominantHand,
        ForehandGrip forehandGrip,
        BackhandType backhandType,
        String playStyle,
        String bio,
        String profileImageUrl,
        PlayPreferences playPreferences

) {

    public static UserProfileResponse from(
            User user,
            UserProfile profile,
            String profileImageUrl
    ) {

        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),

                profile != null && profile.isTennisDetailsPublic(),
                profile == null ? null : profile.getTennisStartedAt(),
                profile == null ? null : profile.getDominantHand(),
                profile == null ? null : profile.getForehandGrip(),
                profile == null ? null : profile.getBackhandType(),
                profile == null ? null : profile.getPlayStyle(),
                profile == null ? null : profile.getBio(),
                profileImageUrl,
                PlayPreferences.from(profile)
        );
    }
}