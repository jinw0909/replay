package com.replay.domain.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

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