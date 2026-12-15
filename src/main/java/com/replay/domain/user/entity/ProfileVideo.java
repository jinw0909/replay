package com.replay.domain.user.entity;

import com.replay.domain.video.entity.Video;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "profile_video",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_profile_video_user_video",
                        columnNames = {"user_id", "video_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_profile_video_video",
                        columnList = "video_id"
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
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @Column(nullable = false)
    private boolean representative;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ProfileVideo(
            User user,
            Video video,
            boolean representative
    ) {
        this.user = user;
        this.video = video;
        this.representative = representative;
    }

    public void changeRepresentative(boolean representative) {
        this.representative = representative;
    }
}
