package com.replay.domain.user.dto;

import com.replay.domain.user.entity.BackhandType;
import com.replay.domain.user.entity.DominantHand;
import com.replay.domain.user.entity.ForehandGrip;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserProfile;

import java.time.LocalDate;

public record PublicProfileResponse(

        Long userId,
        String username,
        String nickname,

        LocalDate tennisStartedAt,
        DominantHand dominantHand,
        ForehandGrip forehandGrip,
        BackhandType backhandType,

        String playStyle,
        String bio,
        String profileImageUrl,
        PlayPreferences playPreferences

) {

    public static PublicProfileResponse from(
            User user,
            UserProfile profile,
            String profileImageUrl
    ) {

        return new PublicProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),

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
