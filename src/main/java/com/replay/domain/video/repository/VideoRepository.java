package com.replay.domain.video.repository;

import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {

    Page<Video> findByOwner_IdAndStatus(
            Long ownerId,
            VideoStatus status,
            Pageable pageable
    );

    Optional<Video> findByIdAndOwner_Id(
            Long id,
            Long ownerId
    );

    Optional<Video> findByOwner_IdAndSha256(
            Long ownerId,
            String sha256
    );

    @Query("""
        SELECT v
        FROM Video v
        WHERE v.owner.id = :ownerId
          AND v.status = :status
          AND (
              :category IS NULL
              OR EXISTS (
                  SELECT vc.id
                  FROM VideoCategoryLink vc
                  JOIN vc.category c
                  LEFT JOIN c.parent p
                  WHERE vc.video = v
                    AND (
                        c.code = :category
                        OR p.code = :category
                    )
              )
          )
          AND (
              :unsorted = false
              OR NOT EXISTS (
                  SELECT vc.id
                  FROM VideoCategoryLink vc
                  WHERE vc.video = v
              )
          )
          AND (:favorite = false OR v.favorite = true)
        """)
    Page<Video> findLibraryVideos(
            @Param("ownerId") Long ownerId,
            @Param("status") VideoStatus status,
            @Param("category") String category,
            @Param("unsorted") boolean unsorted,
            @Param("favorite") boolean favorite,
            Pageable pageable
    );


    @Query("""
    SELECT v.id
    FROM Video v
    WHERE v.owner.id = :ownerId
      AND v.status = :status
      AND (
          :category IS NULL
          OR EXISTS (
              SELECT vc.id
              FROM VideoCategoryLink vc
              JOIN vc.category c
              LEFT JOIN c.parent p
              WHERE vc.video = v
                AND (
                    c.code = :category
                    OR p.code = :category
                )
          )
      )
      AND (
          :unsorted = false
          OR NOT EXISTS (
              SELECT vc.id
              FROM VideoCategoryLink vc
              WHERE vc.video = v
          )
      )
      AND (:favorite = false OR v.favorite = true)
      AND (
          (
              :previous = true
              AND (
                  v.createdAt > :createdAt
                  OR (
                      v.createdAt = :createdAt
                      AND v.id > :videoId
                  )
              )
          )
          OR
          (
              :previous = false
              AND (
                  v.createdAt < :createdAt
                  OR (
                      v.createdAt = :createdAt
                      AND v.id < :videoId
                  )
              )
          )
      )
    """)
    List<Long> findNavigationVideoIds(
            @Param("ownerId") Long ownerId,
            @Param("status") VideoStatus status,
            @Param("category") String category,
            @Param("unsorted") boolean unsorted,
            @Param("favorite") boolean favorite,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("videoId") Long videoId,
            @Param("previous") boolean previous,
            Pageable pageable
    );

}
