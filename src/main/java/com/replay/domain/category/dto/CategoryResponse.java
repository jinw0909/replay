package com.replay.domain.category.dto;

public record CategoryResponse(

        Long id,

        String code,

        String name,

        Long parentId,

        boolean active,

        int displayOrder

) {}