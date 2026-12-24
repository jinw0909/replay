package com.replay.domain.player.dto;

import com.replay.domain.player.entity.*;

import java.time.LocalDate;

public record PlayerProfileResponse(

        Long playerId,
        String username,
        String nickname,
        PlayerRole role,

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

    public static PlayerProfileResponse from(
            Player player,
            PlayerProfile profile,
            String profileImageUrl
    ) {

        return new PlayerProfileResponse(
                player.getId(),
                player.getUsername(),
                player.getNickname(),
                player.getRole(),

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