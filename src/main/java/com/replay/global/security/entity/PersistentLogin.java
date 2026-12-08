package com.replay.global.security.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "persistent_logins",
        indexes = {
                @Index(
                        name = "idx_persistent_logins_username",
                        columnList = "username"
                ),
                @Index(
                        name = "idx_persistent_logins_last_used",
                        columnList = "last_used"
                )
        }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PersistentLogin {

    @Id
    @Column(length = 64)
    private String series;

    @Column(nullable = false, length = 64)
    private String username;

    @Column(nullable = false, length = 64)
    private String token;

    @Column(name = "last_used", nullable = false)
    private LocalDateTime lastUsed;
}