package com.replay.domain.user.repository;

import com.replay.domain.user.entity.UserActivityArea;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserActivityAreaRepository
        extends JpaRepository<UserActivityArea, Long> {

    @Query("""
        SELECT a
        FROM UserActivityArea a
        JOIN FETCH a.region
        WHERE a.user.id = :userId
        ORDER BY a.displayOrder ASC, a.id ASC
        """)
    List<UserActivityArea>
    findAllByUser_IdOrderByDisplayOrderAscIdAsc(
            @Param("userId") Long userId
    );

    @Query("""
        SELECT a
        FROM UserActivityArea a
        JOIN FETCH a.region r
        LEFT JOIN FETCH r.parent p
        LEFT JOIN FETCH p.parent
        WHERE a.user.id = :userId
        ORDER BY a.displayOrder ASC, a.id ASC
        """)
    List<UserActivityArea> findAllWithRegionHierarchy(
            @Param("userId") Long userId
    );
}
