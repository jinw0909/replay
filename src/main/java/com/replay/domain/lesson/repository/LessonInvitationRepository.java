package com.replay.domain.lesson.repository;

import com.replay.domain.lesson.entity.LessonInvitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LessonInvitationRepository
        extends JpaRepository<LessonInvitation, Long> {

    @EntityGraph(attributePaths = {"inviter"})
    Optional<LessonInvitation> findByCodeHash(
            String codeHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM LessonInvitation i
            WHERE i.codeHash = :codeHash
            """)
    Optional<LessonInvitation> findByCodeHashForUpdate(
            @Param("codeHash") String codeHash
    );

    @EntityGraph(attributePaths = {"usedBy"})
    List<LessonInvitation>
    findAllByInviter_IdOrderByCreatedAtDesc(
            Long inviterId
    );

    long countByInviter_IdAndUsedAtIsNullAndRevokedAtIsNullAndExpiresAtAfter(
            Long inviterId,
            Instant now
    );

    @Query("""
        select i.inviter.id
        from LessonInvitation i
        where i.codeHash = :codeHash
        """)
    Optional<Long> findInviterIdByCodeHash(
            @Param("codeHash") String codeHash
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select i
        from LessonInvitation i
        where i.id = :id
        and i.inviter.id = :inviterId
        """)
    Optional<LessonInvitation> findByIdAndInviterIdForUpdate(
            @Param("id") Long id,
            @Param("inviterId") Long inviterId
    );
}
