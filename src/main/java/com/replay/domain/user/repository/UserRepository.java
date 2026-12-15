package com.replay.domain.user.repository;

import com.replay.domain.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    List<User> findTop20ByUsernameStartingWithIgnoreCaseAndEnabledTrueAndIdNotOrderByUsernameAsc(
            String username,
            Long excludedUserId
    );


    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = :username")
    Optional<User> findByUsernameForUpdate(
            @Param("username") String username
    );

    @Query("select u.id from User u where u.username = :username")
    Optional<Long> findIdByUsername(
            @Param("username") String username
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(
            @Param("id") Long id
    );
}
