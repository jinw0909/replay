package com.replay.domain.user.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "user_social_account",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_social_provider_subject",
                        columnNames = {
                                "provider",
                                "provider_subject"
                        }
                ),
                @UniqueConstraint(
                        name = "uk_social_user_provider",
                        columnNames = {
                                "user_id",
                                "provider"
                        }
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSocialAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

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

    public UserSocialAccount(
            User user,
            SocialProvider provider,
            String providerSubject,
            String email
    ) {
        this.user = user;
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.email = email;
    }
}