package com.replay.domain.video.entity;

import com.replay.domain.category.entity.Category;
import com.replay.domain.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.*;

@Entity
@Table(
        name = "video",
        indexes = {
                @Index(
                        name = "idx_videos_owner_created",
                        columnList = "owner_id, created_at"
                )
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_videos_owner_sha256",
                        columnNames = {"owner_id", "sha256"}
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false, unique = true, length = 512)
    private String storageKey;

    @Column(length = 512)
    private String thumbnailKey;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    private Long durationMs;

    @Column(length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoVisibility visibility = VideoVisibility.PRIVATE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private VideoStatus status = VideoStatus.PENDING;

    @Column(nullable = false)
    private boolean favorite = false;

    @Column(columnDefinition = "TEXT")
    private String memo;

    @Column(length = 100)
    private String title;

    private LocalDateTime capturedAt;

    @OneToMany(
            mappedBy = "video",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<VideoCategoryLink> categoryLinks = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public Video(
            User owner,
            String storageKey,
            String originalFilename,
            String contentType,
            long sizeBytes,
            String sha256
    ) {
        this.owner = owner;
        this.storageKey = storageKey;
        this.originalFilename = originalFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.sha256 = sha256;
    }

    public void markReady(Long durationMs, String thumbnailKey) {
        this.durationMs = durationMs;
        this.thumbnailKey = thumbnailKey;
        this.status = VideoStatus.READY;
    }

    public void markFailed() {
        this.status = VideoStatus.FAILED;
    }

    public void changeMemo(String memo) {
        this.memo = memo;
    }

    public void changeFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public void changeCapturedAt(LocalDateTime capturedAt) {
        this.capturedAt = capturedAt;
    }

    public void changeThumbnailKey(String thumbnailKey) {
        this.thumbnailKey = thumbnailKey;
    }

    public void changeCategories(Collection<Category> categories) {

        Set<Long> requestedIds = new HashSet<>();

        for (Category category : categories) {
            requestedIds.add(category.getId());
        }

        categoryLinks.removeIf(link ->
                !requestedIds.contains(
                        link.getCategory().getId()
                )
        );

        Set<Long> existingIds = new HashSet<>();

        for (VideoCategoryLink link : categoryLinks) {
            existingIds.add(link.getCategory().getId());
        }

        for (Category category : categories) {

            if (existingIds.add(category.getId())) {

                categoryLinks.add(
                        new VideoCategoryLink(this, category)
                );
            }
        }
    }

    public void changeVisibility(VideoVisibility visibility) {
        this.visibility = visibility;
    }

    public void changeTitle(String title) {

        this.title = title == null || title.isBlank()
                ? null
                : title.strip();
    }
}