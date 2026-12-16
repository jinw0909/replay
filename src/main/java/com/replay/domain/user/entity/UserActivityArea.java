package com.replay.domain.user.entity;

import com.replay.domain.region.entity.Region;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "user_activity_area",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_user_activity_area",
                        columnNames = {"user_id", "region_id"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_activity_area_region",
                        columnList = "region_id"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserActivityArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "region_id", nullable = false)
    private Region region;

    @Column(nullable = false)
    private boolean primaryArea;

    @Column(nullable = false)
    private int displayOrder;

    public UserActivityArea(
            User user,
            Region region,
            boolean primaryArea,
            int displayOrder
    ) {
        this.user = user;
        this.region = region;
        this.primaryArea = primaryArea;
        this.displayOrder = displayOrder;
    }

    public void update(
            boolean primaryArea,
            int displayOrder
    ) {
        this.primaryArea = primaryArea;
        this.displayOrder = displayOrder;
    }
}
