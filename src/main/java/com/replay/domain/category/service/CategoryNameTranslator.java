package com.replay.domain.category.service;

import com.replay.domain.category.dto.CategoryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CategoryNameTranslator {

    private final MessageSource messageSource;

    public CategoryResponse translate(CategoryResponse category) {

        String name = messageSource.getMessage(
                "category." + category.code(),
                null,
                category.name(),
                LocaleContextHolder.getLocale()
        );

        return new CategoryResponse(
                category.id(),
                category.code(),
                name,
                category.parentId(),
                category.active(),
                category.displayOrder()
        );
    }
}