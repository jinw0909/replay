package com.replay.domain.player.dto;

import com.replay.domain.player.entity.PlayFormat;
import com.replay.domain.player.entity.PlayPurpose;
import com.replay.domain.player.entity.PlayTimeSlot;
import com.replay.domain.player.entity.PlayerProfile;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public record PlayPreferences(

        @NotNull
        @Size(max = 2)
        List<@NotNull PlayFormat> preferredPlayFormats,

        @NotNull
        @Size(max = 6)
        List<@NotNull PlayTimeSlot> preferredTimeSlots,

        @NotNull
        @Size(max = 6)
        List<@NotNull PlayPurpose> playPurposes

) {

    public static PlayPreferences from(PlayerProfile profile) {

        if (profile == null) {

            return new PlayPreferences(
                    List.of(),
                    List.of(),
                    List.of()
            );
        }

        return new PlayPreferences(
                orderedValues(profile.getPreferredPlayFormats()),
                orderedValues(profile.getPreferredTimeSlots()),
                orderedValues(profile.getPlayPurposes())
        );
    }

    private static <T extends Enum<T>> List<T> orderedValues(
            Map<T, Integer> priorities
    ) {

        return priorities.entrySet()
                .stream()
                .sorted(
                        Comparator.comparingInt(
                                (Map.Entry<T, Integer> entry)
                                        -> entry.getValue()
                        ).thenComparing(Map.Entry::getKey)
                )
                .map(Map.Entry::getKey)
                .toList();
    }
}
