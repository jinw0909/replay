package com.replay.domain.player.entity;

import com.replay.domain.video.entity.Video;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "profile_video",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_profile_video_player_video",
                        columnNames = {"player_id", "video_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_profile_video_video",
                        columnList = "video_id"
                ),
                @Index(
                        name = "idx_profile_video_player_category_order",
                        columnList = "player_id, category, display_order"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProfileVideo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @Column(nullable = false)
    private boolean representative;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 32)
    private ProfileVideoCategory category;

    @Column(nullable = false)
    private int displayOrder;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ProfileVideo(
            Player player,
            Video video,
            ProfileVideoCategory category,
            boolean representative,
            int displayOrder
    ) {
        this.player = player;
        this.video = video;
        this.category = category;
        this.representative = representative;
        this.displayOrder = displayOrder;
    }

    public void changeRepresentative(boolean representative) {
        this.representative = representative;
    }

    public void changeCategory(
            ProfileVideoCategory category,
            int displayOrder
    ) {
        this.category = category;
        this.displayOrder = displayOrder;
    }

    public void changeDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }
}
