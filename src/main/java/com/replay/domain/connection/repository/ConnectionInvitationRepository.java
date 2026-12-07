package com.replay.domain.connection.repository;

import com.replay.domain.connection.entity.ConnectionInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ConnectionInvitationRepository
        extends JpaRepository<ConnectionInvitation, Long> {

    @EntityGraph(attributePaths = {"inviter"})
    Optional<ConnectionInvitation> findByCodeHash(
            String codeHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM ConnectionInvitation i
            WHERE i.codeHash = :codeHash
            """)
    Optional<ConnectionInvitation> findByCodeHashForUpdate(
            @Param("codeHash") String codeHash
    );

    @EntityGraph(attributePaths = {"usedBy"})
    List<ConnectionInvitation>
    findAllByInviter_IdOrderByCreatedAtDesc(
            Long inviterId
    );

    long countByInviter_IdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(
            Long inviterId,
            Instant now
    );

    @Query("""
        select i.inviter.id
        from ConnectionInvitation i
        where i.codeHash = :codeHash
        """)
    Optional<Long> findInviterIdByCodeHash(
            @Param("codeHash") String codeHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i
        from ConnectionInvitation i
        where i.id = :id
        and i.inviter.id = :inviterId
        """)
    Optional<ConnectionInvitation> findByIdAndInviterIdForUpdate(
            @Param("id") Long id,
            @Param("inviterId") Long inviterId
    );
}