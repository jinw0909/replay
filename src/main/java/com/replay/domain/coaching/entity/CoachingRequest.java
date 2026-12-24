package com.replay.domain.coaching.entity;

import com.replay.domain.roster.entity.RosterConnection;
import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "coaching_request",
        indexes = {
                @Index(
                        name = "idx_coaching_request_recipient",
                        columnList = "recipient_id, status"
                ),
                @Index(
                        name = "idx_coaching_request_sender",
                        columnList = "sender_id, status"
                ),
                @Index(
                        name = "idx_coaching_request_connection",
                        columnList = "roster_connection_id, status"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CoachingRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roster_connection_id", nullable = false)
    private RosterConnection rosterConnection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private Player sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Player recipient;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "relationship_id")
    private CoachingRelationship relationship;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CoachingRequestType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CoachingRequestStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt;

    public CoachingRequest(
            RosterConnection rosterConnection,
            Player sender,
            Player recipient,
            CoachingRequestType type
    ) {

        if (type != CoachingRequestType.INVITE_COACH) {
            throw new IllegalArgumentException(
                    "Only coach requests are supported"
            );
        }

        if (!rosterConnection.isActive()
                || !rosterConnection.includes(sender.getId())
                || !rosterConnection.includes(recipient.getId())
                || sender.getId().equals(recipient.getId())) {

            throw new IllegalArgumentException(
                    "Invalid coaching request"
            );
        }

        this.rosterConnection = rosterConnection;
        this.sender = sender;
        this.recipient = recipient;
        this.type = type;
        this.status = CoachingRequestStatus.PENDING;
        this.createdAt = LocalDateTime.now();
    }

    public Long getCoachId() {

        return type == CoachingRequestType.INVITE_COACH
                ? recipient.getId()
                : sender.getId();
    }

    public Long getStudentId() {

        return type == CoachingRequestType.INVITE_COACH
                ? sender.getId()
                : recipient.getId();
    }

    public boolean isPending() {
        return status == CoachingRequestStatus.PENDING;
    }

    public void accept(CoachingRelationship relationship) {

        ensurePending();

        if (!relationship.isActive()
                || !relationship.getRosterConnection().getId()
                    .equals(rosterConnection.getId())
                || !relationship.getCoach().getId()
                    .equals(getCoachId())
                || !relationship.getStudent().getId()
                    .equals(getStudentId())) {

            throw new IllegalArgumentException(
                    "Invalid coaching relationship"
            );
        }

        this.relationship = relationship;
        this.status = CoachingRequestStatus.ACCEPTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void reject() {

        ensurePending();

        this.status = CoachingRequestStatus.REJECTED;
        this.resolvedAt = LocalDateTime.now();
    }

    public void cancel() {

        ensurePending();

        this.status = CoachingRequestStatus.CANCELED;
        this.resolvedAt = LocalDateTime.now();
    }

    private void ensurePending() {

        if (!isPending()) {
            throw new IllegalStateException(
                    "Request is not pending"
            );
        }
    }
}
