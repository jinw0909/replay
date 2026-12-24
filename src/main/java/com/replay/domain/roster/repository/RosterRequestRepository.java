package com.replay.domain.roster.repository;

import com.replay.domain.roster.entity.RosterRequest;
import com.replay.domain.roster.entity.RosterRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface RosterRequestRepository
        extends JpaRepository<RosterRequest, Long> {

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<RosterRequest>
    findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
            Long recipientId,
            RosterRequestStatus status
    );

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<RosterRequest>
    findAllBySender_IdAndStatusOrderByCreatedAtDesc(
            Long senderId,
            RosterRequestStatus status
    );

    Optional<RosterRequest>
    findBySender_IdAndRecipient_IdAndStatus(
            Long senderId,
            Long recipientId,
            RosterRequestStatus status
    );

    boolean existsBySender_IdAndRecipient_IdAndStatus(
            Long senderId,
            Long recipientId,
            RosterRequestStatus status
    );

    long countByRecipient_IdAndStatus(
            Long recipientId,
            RosterRequestStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM RosterRequest r
            WHERE r.id = :id
            """)
    Optional<RosterRequest> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT
                r.sender.id AS senderId,
                r.recipient.id AS recipientId
            FROM RosterRequest r
            WHERE r.id = :id
              AND r.recipient.id = :recipientId
            """)
    Optional<ParticipantIds> findRecipientParticipantIds(
            @Param("id") Long id,
            @Param("recipientId") Long recipientId
    );

    interface ParticipantIds {

        Long getSenderId();

        Long getRecipientId();
    }
}
