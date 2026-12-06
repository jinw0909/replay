package com.replay.domain.connection.entity;

import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(
        name = "connection_invitation",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_connection_invitation_code",
                        columnNames = "code_hash"
                )
        },
        indexes = {
                @Index(
                        name = "idx_invitation_inviter_created",
                        columnList = "inviter_id, created_at"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ConnectionInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inviter_id", nullable = false)
    private User inviter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private InvitationType type;

    @Column(
            name = "code_hash",
            nullable = false,
            length = 64
    )
    private String codeHash;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "used_by_id")
    private User usedBy;

    private Instant usedAt;

    private Instant revokedAt;

    public ConnectionInvitation(
            User inviter,
            InvitationType type,
            String codeHash,
            Instant createdAt,
            Instant expiresAt
    ) {
        this.inviter = inviter;
        this.type = type;
        this.codeHash = codeHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isUsed() {
        return usedAt != null;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public boolean isAvailable(Instant now) {

        return !isUsed()
                && !isRevoked()
                && !isExpired(now);
    }

    public void use(User user, Instant now) {

        if (!isAvailable(now)) {
            throw new IllegalStateException(
                    "Invitation is not available"
            );
        }

        this.usedBy = user;
        this.usedAt = now;
    }

    public void revoke(Instant now) {

        if (!isAvailable(now)) {
            throw new IllegalStateException(
                    "Invitation is not available"
            );
        }

        this.revokedAt = now;
    }

    public InvitationStatus getStatus(Instant now) {

        if (isUsed()) {
            return InvitationStatus.USED;
        }

        if (isRevoked()) {
            return InvitationStatus.REVOKED;
        }

        if (isExpired(now)) {
            return InvitationStatus.EXPIRED;
        }

        return InvitationStatus.AVAILABLE;
    }
}