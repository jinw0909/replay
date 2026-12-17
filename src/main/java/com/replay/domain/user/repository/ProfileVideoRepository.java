package com.replay.domain.user.repository;

import com.replay.domain.user.entity.ProfileVideo;
import com.replay.domain.user.entity.ProfileVideoCategory;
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
    findAllByUser_IdAndVideo_StatusOrderByDisplayOrderAscIdAsc(
            Long userId,
            VideoStatus status
    );

    @EntityGraph(attributePaths = {"video"})
    Optional<ProfileVideo> findByUser_IdAndVideo_Id(
            Long userId,
            Long videoId
    );

    long countByUser_Id(Long userId);

    long countByUser_IdAndCategory(
            Long userId,
            ProfileVideoCategory category
    );

    @EntityGraph(attributePaths = {"video"})
    List<ProfileVideo>
    findAllByUser_IdAndCategoryAndVideo_StatusOrderByDisplayOrderAscIdAsc(
            Long userId,
            ProfileVideoCategory category,
            VideoStatus status
    );

    @Modifying
    @Query("""
        UPDATE ProfileVideo pv
        SET pv.representative = false
        WHERE pv.user.id = :userId
          AND pv.representative = true
          AND pv.video.id <> :videoId
        """)
    void clearOtherRepresentatives(
            @Param("userId") Long userId,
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
        WHERE pv.user.id = :userId
          AND pv.category = :category
        """)
    int findMaxDisplayOrder(
            @Param("userId") Long userId,
            @Param("category") ProfileVideoCategory category
    );

}
