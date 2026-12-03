package com.replay.domain.video.dto;

import com.replay.domain.category.dto.CategoryResponse;

public record VideoCategoryRow(

        Long videoId,

        Long categoryId,

        String code,

        String name,

        Long parentId,

        boolean active,

        int displayOrder

) {

    public CategoryResponse toCategoryResponse() {

        return new CategoryResponse(
                categoryId,
                code,
                name,
                parentId,
                active,
                displayOrder
        );
    }
}