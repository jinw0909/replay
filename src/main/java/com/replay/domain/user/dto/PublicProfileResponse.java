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

    public static PublicProfileResponse from(
            User user,
            UserProfile profile,
            String profileImageUrl
    ) {

        boolean detailsPublic =
                profile != null && profile.isTennisDetailsPublic();

        return new PublicProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getNickname(),

                detailsPublic,
                detailsPublic ? profile.getTennisStartedAt() : null,
                detailsPublic ? profile.getDominantHand() : null,
                detailsPublic ? profile.getForehandGrip() : null,
                detailsPublic ? profile.getBackhandType() : null,

                detailsPublic ? profile.getPlayStyle() : null,
                profile == null ? null : profile.getBio(),

                profileImageUrl,
                PlayPreferences.from(profile)
        );
    }
}
