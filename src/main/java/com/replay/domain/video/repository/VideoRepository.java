package com.replay.domain.video.repository;

import com.replay.domain.video.entity.Video;
import com.replay.domain.video.entity.VideoStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    @EntityGraph(attributePaths = {"owner"})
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
          AND (
              :dateFrom IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) >= :dateFrom
          )
          AND (
              :dateTo IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) < :dateTo
          )
        """)
    Page<Video> findLibraryVideos(
            @Param("ownerId") Long ownerId,
            @Param("status") VideoStatus status,
            @Param("category") String category,
            @Param("unsorted") boolean unsorted,
            @Param("favorite") boolean favorite,
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo,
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
              :dateFrom IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) >= :dateFrom
          )
          AND (
              :dateTo IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) < :dateTo
          )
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
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo,
            @Param("createdAt") LocalDateTime createdAt,
            @Param("videoId") Long videoId,
            @Param("previous") boolean previous,
            Pageable pageable
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT v
    FROM Video v
    WHERE v.id = :videoId
      AND v.owner.id = :ownerId
    """)
    Optional<Video> findOwnedVideoForUpdate(
            @Param("videoId") Long videoId,
            @Param("ownerId") Long ownerId
    );

    @EntityGraph(attributePaths = {"owner"})
    @Query("""
    SELECT v
    FROM Video v
    WHERE v.id = :videoId
      AND (
          v.owner.id = :playerId
          OR EXISTS (
              SELECT g.id
              FROM VideoAccessGrant g
              WHERE g.video = v
                AND g.recipient.id = :playerId
          )
      )
    """)
    Optional<Video> findAccessibleVideo(
            @Param("videoId") Long videoId,
            @Param("playerId") Long playerId
    );


    @EntityGraph(attributePaths = {"owner"})
    @Query("""
    SELECT v
    FROM Video v
    WHERE v.status = :status
      AND v.owner.id <> :playerId
      AND EXISTS (
          SELECT g.id
          FROM VideoAccessGrant g
          WHERE g.video = v
            AND g.recipient.id = :playerId
      )
    """)
    Page<Video> findSharedVideos(
            @Param("playerId") Long playerId,
            @Param("status") VideoStatus status,
            Pageable pageable
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT v
    FROM Video v
    WHERE v.id IN (:videoIds)
      AND v.owner.id = :ownerId
    ORDER BY v.id
    """)
    List<Video> findOwnedVideosForUpdate(
            @Param("videoIds") List<Long> videoIds,
            @Param("ownerId") Long ownerId
    );


    @Query("""
        SELECT CAST(COALESCE(v.capturedAt, v.createdAt) AS LocalDate),
               COUNT(v.id)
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
              :dateFrom IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) >= :dateFrom
          )
          AND (
              :dateTo IS NULL
              OR COALESCE(v.capturedAt, v.createdAt) < :dateTo
          )
        GROUP BY CAST(COALESCE(v.capturedAt, v.createdAt) AS LocalDate)
        ORDER BY CAST(COALESCE(v.capturedAt, v.createdAt) AS LocalDate)
        """)
    List<Object[]> findCalendarCounts(
            @Param("ownerId") Long ownerId,
            @Param("status") VideoStatus status,
            @Param("category") String category,
            @Param("unsorted") boolean unsorted,
            @Param("favorite") boolean favorite,
            @Param("dateFrom") LocalDateTime dateFrom,
            @Param("dateTo") LocalDateTime dateTo
    );


    @Query("""
        SELECT MAX(COALESCE(v.capturedAt, v.createdAt))
        FROM Video v
        WHERE v.owner.id = :ownerId
          AND v.status = :status
        """)
    Optional<LocalDateTime> findLatestLibraryDate(
            @Param("ownerId") Long ownerId,
            @Param("status") VideoStatus status
    );

}
