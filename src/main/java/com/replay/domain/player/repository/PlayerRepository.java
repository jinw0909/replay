package com.replay.domain.player.repository;

import com.replay.domain.player.entity.Player;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, Long> {

    Optional<Player> findByUsername(String username);

    boolean existsByUsername(String username);

    List<Player> findTop20ByUsernameStartingWithIgnoreCaseAndEnabledTrueAndIdNotOrderByUsernameAsc(
            String username,
            Long excludedPlayerId
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Player u where u.username = :username")
    Optional<Player> findByUsernameForUpdate(
            @Param("username") String username
    );

    @Query("select u.id from Player u where u.username = :username")
    Optional<Long> findIdByUsername(
            @Param("username") String username
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Player u where u.id = :id")
    Optional<Player> findByIdForUpdate(
            @Param("id") Long id
    );
}
