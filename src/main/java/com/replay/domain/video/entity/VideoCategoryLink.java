package com.replay.domain.video.entity;

import com.replay.domain.category.entity.Category;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "video_category",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_video_category",
                        columnNames = {"video_id", "category_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_video_category_category",
                        columnList = "category_id"
                ),
                @Index(
                        name = "idx_video_category_video_priority",
                        columnList = "video_id, priority"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VideoCategoryLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false)
    private int priority;

    public VideoCategoryLink(
            Video video,
            Category category,
            int priority
    ) {
        this.video = video;
        this.category = category;
        this.priority = priority;
    }

    public void changePriority(int priority) {
        this.priority = priority;
    }
}