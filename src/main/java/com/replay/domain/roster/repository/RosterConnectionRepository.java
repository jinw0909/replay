package com.replay.domain.roster.repository;

import com.replay.domain.roster.entity.RosterConnection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RosterConnectionRepository
        extends JpaRepository<RosterConnection, Long> {

    Optional<RosterConnection> findByPlayerLow_IdAndPlayerHigh_Id(
            Long playerLowId,
            Long playerHighId
    );

    @EntityGraph(attributePaths = {"playerLow", "playerHigh"})
    @Query("""
            SELECT c
            FROM RosterConnection c
            WHERE c.endedAt IS NULL
              AND (
                  c.playerLow.id = :playerId
                  OR c.playerHigh.id = :playerId
              )
            ORDER BY c.connectedAt DESC, c.id DESC
            """)
    List<RosterConnection> findActiveByPlayerId(
            @Param("playerId") Long playerId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT c
            FROM RosterConnection c
            WHERE c.id = :id
            """)
    Optional<RosterConnection> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT
                c.playerLow.id AS firstId,
                c.playerHigh.id AS secondId
            FROM RosterConnection c
            WHERE c.id = :id
              AND (
                  c.playerLow.id = :playerId
                  OR c.playerHigh.id = :playerId
              )
            """)
    Optional<ParticipantIds> findParticipantIds(
            @Param("id") Long id,
            @Param("playerId") Long playerId
    );

    interface ParticipantIds {

        Long getFirstId();

        Long getSecondId();
    }
}
