package com.replay.domain.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;


@Entity
@Table(name = "user_profile")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserProfile {

    @Id
    private Long userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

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

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PlayFormat preferredPlayFormat;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "user_play_availability",
            joinColumns = @JoinColumn(name = "user_id"),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_user_play_availability",
                    columnNames = {"user_id", "time_slot"}
            ),
            indexes = @Index(
                    name = "idx_play_availability_search",
                    columnList = "time_slot, user_id"
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "time_slot", length = 32, nullable = false)
    private Set<PlayTimeSlot> preferredTimeSlots = new HashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "user_play_purpose",
            joinColumns = @JoinColumn(name = "user_id"),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_user_play_purpose",
                    columnNames = {"user_id", "purpose"}
            ),
            indexes = @Index(
                    name = "idx_play_purpose_search",
                    columnList = "purpose, user_id"
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", length = 32, nullable = false)
    private Set<PlayPurpose> playPurposes = new HashSet<>();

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

    public UserProfile(User user) {
        this.user = user;
    }

    public void changeProfileImageKey(String profileImageKey) {
        this.profileImageKey = profileImageKey;
    }

    public void updatePlayPreferences(
            PlayFormat preferredPlayFormat,
            Set<PlayTimeSlot> preferredTimeSlots,
            Set<PlayPurpose> playPurposes
    ) {

        this.preferredPlayFormat = preferredPlayFormat;

        if (!this.preferredTimeSlots.equals(preferredTimeSlots)) {

            this.preferredTimeSlots.retainAll(preferredTimeSlots);
            this.preferredTimeSlots.addAll(preferredTimeSlots);
        }

        if (!this.playPurposes.equals(playPurposes)) {

            this.playPurposes.retainAll(playPurposes);
            this.playPurposes.addAll(playPurposes);
        }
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