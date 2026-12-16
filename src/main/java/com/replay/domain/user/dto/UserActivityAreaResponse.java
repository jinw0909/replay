package com.replay.domain.user.dto;

public record UserActivityAreaResponse(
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
