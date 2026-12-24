package com.replay.domain.player.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "player_social_account",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_social_provider_subject",
                        columnNames = {
                                "provider",
                                "provider_subject"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_social_player_provider",
                        columnNames = {
                                "player_id",
                                "provider"
                        }
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlayerSocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    @Column(
            name = "provider_subject",
            nullable = false,
            length = 255,
            columnDefinition = "varchar(255) COLLATE utf8mb4_bin"
    )
    private String providerSubject;

    @Column(length = 320)
    private String email;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public PlayerSocialAccount(
            Player player,
            SocialProvider provider,
            String providerSubject,
            String email
    ) {
        this.player = player;
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.email = email;
    }
}