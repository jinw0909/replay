package com.replay.domain.player.dto;

public record PlayerActivityAreaResponse(
        Long regionId,
        String countryCode,
        String code,
        String name,
        String nameEn,
        String fullName,
        String fullNameEn,
        boolean primary,
        int displayOrder
) {
}
