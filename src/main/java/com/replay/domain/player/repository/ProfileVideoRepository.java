package com.replay.domain.player.repository;

import com.replay.domain.player.entity.ProfileVideo;
import com.replay.domain.player.entity.ProfileVideoCategory;
import com.replay.domain.video.entity.VideoStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProfileVideoRepository
        extends JpaRepository<ProfileVideo, Long> {

    @EntityGraph(attributePaths = {"video"})
    List<ProfileVideo>
    findAllByPlayer_IdAndVideo_StatusOrderByDisplayOrderAscIdAsc(
            Long playerId,
            VideoStatus status
    );

    @EntityGraph(attributePaths = {"video"})
    Optional<ProfileVideo> findByPlayer_IdAndVideo_Id(
            Long playerId,
            Long videoId
    );

    long countByPlayer_Id(Long playerId);

    long countByPlayer_IdAndCategory(
            Long playerId,
            ProfileVideoCategory category
    );

    @EntityGraph(attributePaths = {"video"})
    List<ProfileVideo>
    findAllByPlayer_IdAndCategoryAndVideo_StatusOrderByDisplayOrderAscIdAsc(
            Long playerId,
            ProfileVideoCategory category,
            VideoStatus status
    );

    @Modifying
    @Query("""
        UPDATE ProfileVideo pv
        SET pv.representative = false
        WHERE pv.player.id = :playerId
          AND pv.representative = true
          AND pv.video.id <> :videoId
        """)
    void clearOtherRepresentatives(
            @Param("playerId") Long playerId,
            @Param("videoId") Long videoId
    );

    @Modifying
    @Query("""
        DELETE FROM ProfileVideo pv
        WHERE pv.video.id = :videoId
        """)
    void deleteAllByVideo_Id(
            @Param("videoId") Long videoId
    );

    @Query("""
        SELECT COALESCE(MAX(pv.displayOrder), -1)
        FROM ProfileVideo pv
        WHERE pv.player.id = :playerId
          AND pv.category = :category
        """)
    int findMaxDisplayOrder(
            @Param("playerId") Long playerId,
            @Param("category") ProfileVideoCategory category
    );

}
