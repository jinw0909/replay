package com.replay.domain.region.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "region",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_region_country_code",
                        columnNames = {"country_code", "code"}
                )
        },
        indexes = {
                @Index(
                        name = "idx_region_parent_order",
                        columnList = "parent_id, active, display_order"
                )
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Region {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2)
    private String countryCode;

    @Column(nullable = false, length = 32)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private Region parent;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String nameEn;

    @Column(nullable = false)
    private boolean selectable;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private int displayOrder;

    public Region(
            String countryCode,
            String code,
            Region parent,
            String name,
            String nameEn,
            boolean selectable,
            int displayOrder
    ) {
        this.countryCode = countryCode;
        this.code = code;
        this.parent = parent;
        this.name = name;
        this.nameEn = nameEn;
        this.selectable = selectable;
        this.displayOrder = displayOrder;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }
}
