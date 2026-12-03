package com.replay.domain.video.repository;

import com.replay.domain.video.dto.VideoCategoryRow;
import com.replay.domain.video.entity.VideoCategoryLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface VideoCategoryLinkRepository
        extends JpaRepository<VideoCategoryLink, Long> {

    @Query("""
            SELECT new com.replay.domain.video.dto.VideoCategoryRow(
                vc.video.id,
                c.id,
                c.code,
                c.name,
                p.id,
                c.active,
                c.displayOrder
            )
            FROM VideoCategoryLink vc
            JOIN vc.category c
            LEFT JOIN c.parent p
            WHERE vc.video.id IN :videoIds
            ORDER BY
                vc.video.id,
                COALESCE(p.displayOrder, c.displayOrder),
                c.displayOrder,
                c.id
            """)
    List<VideoCategoryRow> findCategoryRowsByVideoIds(
            @Param("videoIds") Collection<Long> videoIds
    );
}