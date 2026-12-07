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

    boolean existsByVideo_IdAndConnection_Id(
            Long videoId,
            Long connectionId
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
        WHERE g.connection.id = :connectionId
        """)
    void deleteAllByConnection_Id(
            @Param("connectionId") Long connectionId
    );


    @Query("""
    SELECT
        g.video.id AS videoId,
        g.connection.id AS connectionId
    FROM VideoAccessGrant g
    WHERE g.video.id IN (:videoIds)
      AND g.connection.id IN (:connectionIds)
    """)
    List<GrantIds> findExistingGrantIds(
            @Param("videoIds") List<Long> videoIds,
            @Param("connectionIds") List<Long> connectionIds
    );

    interface GrantIds {

        Long getVideoId();

        Long getConnectionId();
    }
}