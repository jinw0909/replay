package com.replay.domain.connection.repository;

import com.replay.domain.connection.entity.Connection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConnectionRepository
        extends JpaRepository<Connection, Long> {

    Optional<Connection> findByUserLow_IdAndUserHigh_Id(
            Long userLowId,
            Long userHighId
    );

    @EntityGraph(attributePaths = {"userLow", "userHigh"})
    @Query("""
            SELECT c
            FROM PlayerConnection c
            WHERE c.endedAt IS NULL
              AND (
                  c.userLow.id = :userId
                  OR c.userHigh.id = :userId
              )
            ORDER BY c.connectedAt DESC, c.id DESC
            """)
    List<Connection> findActiveByUserId(
            @Param("userId") Long userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM PlayerConnection c
            WHERE c.id = :id
            """)
    Optional<Connection> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT
                c.userLow.id AS firstId,
                c.userHigh.id AS secondId
            FROM PlayerConnection c
            WHERE c.id = :id
              AND (
                  c.userLow.id = :userId
                  OR c.userHigh.id = :userId
              )
            """)
    Optional<ParticipantIds> findParticipantIds(
            @Param("id") Long id,
            @Param("userId") Long userId
    );

    interface ParticipantIds {

        Long getFirstId();

        Long getSecondId();
    }
}
