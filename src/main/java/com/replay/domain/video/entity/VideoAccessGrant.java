package com.replay.domain.video.entity;

import com.replay.domain.connection.entity.UserConnection;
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
                        name = "uk_video_access_grant",
                        columnNames = {"video_id", "connection_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_video_access_grant_connection",
                        columnList = "connection_id"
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
    @JoinColumn(name = "connection_id", nullable = false)
    private UserConnection connection;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public VideoAccessGrant(
            Video video,
            UserConnection connection
    ) {
        this.video = video;
        this.connection = connection;
    }
}