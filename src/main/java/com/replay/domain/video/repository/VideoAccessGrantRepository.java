package com.replay.domain.video.repository;

import com.replay.domain.video.entity.VideoAccessGrant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface VideoAccessGrantRepository
        extends JpaRepository<VideoAccessGrant, Long> {

    List<VideoAccessGrant> findAllByVideo_Id(Long videoId);

    boolean existsByVideo_IdAndRecipient_Id(
            Long videoId,
            Long recipientId
    );

    @Modifying
    @Query("""
        DELETE FROM VideoAccessGrant g
        WHERE g.video.id = :videoId
        """)
    void deleteAllByVideo_Id(@Param("videoId") Long videoId);

    @Modifying
    @Query("""
        DELETE FROM VideoAccessGrant g
        WHERE g.video.id = :videoId
          AND g.recipient.id = :recipientId
        """)
    void deleteByVideoIdAndRecipientId(
            @Param("videoId") Long videoId,
            @Param("recipientId") Long recipientId
    );

    @Query("""
        SELECT
            g.video.id AS videoId,
            g.recipient.id AS recipientId
        FROM VideoAccessGrant g
        WHERE g.video.id IN (:videoIds)
          AND g.recipient.id IN (:recipientIds)
        """)
    List<GrantIds> findExistingGrantIds(
            @Param("videoIds") List<Long> videoIds,
            @Param("recipientIds") List<Long> recipientIds
    );

    interface GrantIds {

        Long getVideoId();

        Long getRecipientId();
    }
}
