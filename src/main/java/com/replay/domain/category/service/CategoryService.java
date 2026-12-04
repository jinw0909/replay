package com.replay.domain.category.service;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.repository.CategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final CategoryNameTranslator categoryNameTranslator;

    public List<CategoryResponse> getCategories() {

        return categoryRepository.findActiveCategories()
                .stream()
                .map(categoryNameTranslator::translate)
                .toList();
    }
}