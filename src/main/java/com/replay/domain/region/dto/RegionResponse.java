package com.replay.domain.region.dto;

import com.replay.domain.region.entity.Region;

public record RegionResponse(
        Long id,
        String countryCode,
        String code,
        Long parentId,
        String name,
        String nameEn,
        boolean selectable,
        int displayOrder
) {

    public static RegionResponse from(Region region) {

        return new RegionResponse(
                region.getId(),
                region.getCountryCode(),
                region.getCode(),
                region.getParent() == null
                        ? null
                        : region.getParent().getId(),
                region.getName(),
                region.getNameEn(),
                region.isSelectable(),
                region.getDisplayOrder()
        );
    }
}
