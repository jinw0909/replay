package com.replay.domain.player.dto;

import com.replay.domain.player.entity.*;

import java.time.LocalDate;

public record PublicProfileResponse(

        Long playerId,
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
            Player player,
            PlayerProfile profile,
            String profileImageUrl
    ) {

        boolean detailsPublic =
                profile != null && profile.isTennisDetailsPublic();

        return new PublicProfileResponse(
                player.getId(),
                player.getUsername(),
                player.getNickname(),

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
