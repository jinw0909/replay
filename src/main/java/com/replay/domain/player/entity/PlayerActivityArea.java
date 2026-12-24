package com.replay.domain.player.entity;

import com.replay.domain.region.entity.Region;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "player_activity_area",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_player_activity_area",
                        columnNames = {"player_id", "region_id"}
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
public class PlayerActivityArea {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "region_id", nullable = false)
    private Region region;

    @Column(nullable = false)
    private boolean primaryArea;

    @Column(nullable = false)
    private int displayOrder;

    public PlayerActivityArea(
            Player player,
            Region region,
            boolean primaryArea,
            int displayOrder
    ) {
        this.player = player;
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
