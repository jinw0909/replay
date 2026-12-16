package com.replay.domain.user.dto;

import com.replay.domain.user.entity.PlayFormat;
import com.replay.domain.user.entity.PlayPurpose;
import com.replay.domain.user.entity.PlayTimeSlot;
import com.replay.domain.user.entity.UserProfile;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PlayPreferences(

        PlayFormat preferredPlayFormat,

        @NotNull
        @Size(max = 6)
        List<@NotNull PlayTimeSlot> preferredTimeSlots,

        @NotNull
        @Size(max = 6)
        List<@NotNull PlayPurpose> playPurposes

) {

    public static PlayPreferences from(UserProfile profile) {

        if (profile == null) {

            return new PlayPreferences(
                    null,
                    List.of(),
                    List.of()
            );
        }

        return new PlayPreferences(
                profile.getPreferredPlayFormat(),
                profile.getPreferredTimeSlots()
                        .stream()
                        .sorted()
                        .toList(),
                profile.getPlayPurposes()
                        .stream()
                        .sorted()
                        .toList()
        );
    }
}
