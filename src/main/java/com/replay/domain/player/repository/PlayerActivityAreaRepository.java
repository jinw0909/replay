package com.replay.domain.player.repository;

import com.replay.domain.player.entity.PlayerActivityArea;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PlayerActivityAreaRepository
        extends JpaRepository<PlayerActivityArea, Long> {

    @Query("""
        SELECT a
        FROM PlayerActivityArea a
        JOIN FETCH a.region
        WHERE a.player.id = :playerId
        ORDER BY a.displayOrder ASC, a.id ASC
        """)
    List<PlayerActivityArea>
    findAllByPlayer_IdOrderByDisplayOrderAscIdAsc(
            @Param("playerId") Long playerId
    );

    @Query("""
        SELECT a
        FROM PlayerActivityArea a
        JOIN FETCH a.region r
        LEFT JOIN FETCH r.parent p
        LEFT JOIN FETCH p.parent
        WHERE a.player.id = :playerId
        ORDER BY a.displayOrder ASC, a.id ASC
        """)
    List<PlayerActivityArea> findAllWithRegionHierarchy(
            @Param("playerId") Long playerId
    );
}
