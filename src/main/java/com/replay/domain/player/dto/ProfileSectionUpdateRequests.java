package com.replay.domain.player.dto;

import com.replay.domain.player.entity.BackhandType;
import com.replay.domain.player.entity.DominantHand;
import com.replay.domain.player.entity.ForehandGrip;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public final class ProfileSectionUpdateRequests {

    private ProfileSectionUpdateRequests() {}

    public record Basic(
            @NotBlank
            @Size(max = 50)
            String nickname
    ) {}

    public record Matching(
            @NotNull
            @Valid
            PlayPreferences playPreferences
    ) {}

    public record TennisDetails(
            @PastOrPresent
            LocalDate tennisStartedAt,
            DominantHand dominantHand,
            ForehandGrip forehandGrip,
            BackhandType backhandType,

            @Size(max = 100)
            String playStyle
    ) {}

    public record Bio(
            @Size(max = 500)
            String bio
    ) {}

    public record Visibility(
            @NotNull
            Boolean tennisDetailsPublic
    ) {}
}
