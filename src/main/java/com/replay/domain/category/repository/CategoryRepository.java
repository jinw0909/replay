package com.replay.domain.category.repository;

import com.replay.domain.category.dto.CategoryResponse;
import com.replay.domain.category.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository
        extends JpaRepository<Category, Long> {

    Optional<Category> findByCode(String code);

    List<Category> findAllByOrderByDisplayOrderAscIdAsc();

    @Query("""
            SELECT new com.replay.domain.category.dto.CategoryResponse(
                c.id,
                c.code,
                c.name,
                p.id,
                c.active,
                c.displayOrder
            )
            FROM Category c
            LEFT JOIN c.parent p
            WHERE c.active = true
              AND (p.id IS NULL OR p.active = true)
            ORDER BY
                COALESCE(p.displayOrder, c.displayOrder),
                CASE WHEN p.id IS NULL THEN 0 ELSE 1 END,
                c.displayOrder,
                c.id
            """)
    List<CategoryResponse> findActiveCategories();


    @Query("""
        SELECT c
        FROM Category c
        LEFT JOIN FETCH c.parent
        WHERE c.id IN :ids
        """)
    List<Category> findAllWithParentByIds(
            @Param("ids") Collection<Long> ids
    );


}