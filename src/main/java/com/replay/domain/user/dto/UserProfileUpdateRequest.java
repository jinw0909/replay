package com.replay.domain.user.dto;

import com.replay.domain.user.entity.BackhandType;
import com.replay.domain.user.entity.DominantHand;
import com.replay.domain.user.entity.ForehandGrip;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UserProfileUpdateRequest(

        @NotBlank
        @Size(max = 50)
        String nickname,

        @PastOrPresent
        LocalDate tennisStartedAt,

        DominantHand dominantHand,

        ForehandGrip forehandGrip,

        BackhandType backhandType,

        @Size(max = 100)
        String playStyle,

        @Size(max = 500)
        String bio,

        @Valid
        PlayPreferences playPreferences

) {}