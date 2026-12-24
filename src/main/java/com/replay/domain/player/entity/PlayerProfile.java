package com.replay.domain.player.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Entity
@Table(name = "player_profile")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlayerProfile {

    @Id
    private Long playerId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(nullable = false)
    private boolean tennisDetailsPublic = false;

    private LocalDate tennisStartedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private DominantHand dominantHand;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ForehandGrip forehandGrip;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private BackhandType backhandType;

    @ElementCollection(fetch = FetchType.LAZY)
    @BatchSize(size = 32)
    @CollectionTable(
            name = "player_play_format",
            joinColumns = @JoinColumn(name = "player_id"),
            indexes = @Index(
                    name = "idx_play_format_search",
                    columnList = "play_format, player_id"
            )
    )
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "play_format", length = 20, nullable = false)
    @Column(name = "priority", nullable = false)
    private Map<PlayFormat, Integer> preferredPlayFormats =
            new HashMap<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @BatchSize(size = 32)
    @CollectionTable(
            name = "player_play_availability",
            joinColumns = @JoinColumn(name = "player_id"),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_player_play_availability",
                    columnNames = {"player_id", "time_slot"}
            ),
            indexes = @Index(
                    name = "idx_play_availability_search",
                    columnList = "time_slot, player_id"
            )
    )
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "time_slot", length = 32, nullable = false)
    @Column(name = "priority", nullable = false)
    private Map<PlayTimeSlot, Integer> preferredTimeSlots =
            new HashMap<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @BatchSize(size = 32)
    @CollectionTable(
            name = "player_play_purpose",
            joinColumns = @JoinColumn(name = "player_id"),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_player_play_purpose",
                    columnNames = {"player_id", "purpose"}
            ),
            indexes = @Index(
                    name = "idx_play_purpose_search",
                    columnList = "purpose, player_id"
            )
    )
    @MapKeyEnumerated(EnumType.STRING)
    @MapKeyColumn(name = "purpose", length = 32, nullable = false)
    @Column(name = "priority", nullable = false)
    private Map<PlayPurpose, Integer> playPurposes =
            new HashMap<>();

    @Column(length = 100)
    private String playStyle;

    @Column(length = 500)
    private String bio;

    @Column(length = 512)
    private String profileImageKey;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public PlayerProfile(Player player) {
        this.player = player;
    }

    public void changeProfileImageKey(String profileImageKey) {
        this.profileImageKey = profileImageKey;
    }

    public void updatePlayPreferences(
            List<PlayFormat> preferredPlayFormats,
            List<PlayTimeSlot> preferredTimeSlots,
            List<PlayPurpose> playPurposes
    ) {

        updatePriorities(
                this.preferredPlayFormats,
                preferredPlayFormats
        );

        updatePriorities(
                this.preferredTimeSlots,
                preferredTimeSlots
        );

        updatePriorities(
                this.playPurposes,
                playPurposes
        );
    }

    private static <T> void updatePriorities(
            Map<T, Integer> current,
            List<T> requested
    ) {

        Map<T, Integer> priorities = new HashMap<>();

        for (int i = 0; i < requested.size(); i++) {

            priorities.put(requested.get(i), i + 1);
        }

        if (!current.equals(priorities)) {

            current.keySet().retainAll(priorities.keySet());
            current.putAll(priorities);
        }
    }

    public void updateTennisDetails(
            LocalDate tennisStartedAt,
            DominantHand dominantHand,
            ForehandGrip forehandGrip,
            BackhandType backhandType,
            String playStyle,
            boolean tennisDetailsPublic
    ) {
        this.tennisStartedAt = tennisStartedAt;
        this.dominantHand = dominantHand;
        this.forehandGrip = forehandGrip;
        this.backhandType = backhandType;
        this.playStyle = playStyle;
        this.tennisDetailsPublic = tennisDetailsPublic;
    }

    public void changeTennisDetailsPublic(boolean value) {
        this.tennisDetailsPublic = value;
    }

    public void updateBio(String bio) {
        this.bio = bio;
    }

    public void update(
            LocalDate tennisStartedAt,
            DominantHand dominantHand,
            ForehandGrip forehandGrip,
            BackhandType backhandType,
            String playStyle,
            String bio
    ) {
        this.tennisStartedAt = tennisStartedAt;
        this.dominantHand = dominantHand;
        this.forehandGrip = forehandGrip;
        this.backhandType = backhandType;
        this.playStyle = playStyle;
        this.bio = bio;
    }
}