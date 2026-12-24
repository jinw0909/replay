package com.replay.domain.video.entity;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "video_access_grant",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_video_access_grant_recipient",
                        columnNames = {"video_id", "recipient_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_video_access_grant_recipient",
                        columnList = "recipient_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VideoAccessGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "recipient_id",
            nullable = false,
            foreignKey = @ForeignKey(
                    name = "fk_video_access_grant_recipient"
            )
    )
    private Player recipient;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public VideoAccessGrant(
            Video video,
            Player recipient
    ) {
        this.video = video;
        this.recipient = recipient;
    }
}
