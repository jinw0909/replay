package com.replay.domain.connection.repository;

import com.replay.domain.connection.entity.ConnectionRequest;
import com.replay.domain.connection.entity.ConnectionRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConnectionRequestRepository
        extends JpaRepository<ConnectionRequest, Long> {

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<ConnectionRequest>
    findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
            Long recipientId,
            ConnectionRequestStatus status
    );

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<ConnectionRequest>
    findAllBySender_IdAndStatusOrderByCreatedAtDesc(
            Long senderId,
            ConnectionRequestStatus status
    );

    Optional<ConnectionRequest>
    findBySender_IdAndRecipient_IdAndStatus(
            Long senderId,
            Long recipientId,
            ConnectionRequestStatus status
    );

    boolean existsBySender_IdAndRecipient_IdAndStatus(
            Long senderId,
            Long recipientId,
            ConnectionRequestStatus status
    );

    long countByRecipient_IdAndStatus(
            Long recipientId,
            ConnectionRequestStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM ConnectionRequest r
            WHERE r.id = :id
            """)
    Optional<ConnectionRequest> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT
                r.sender.id AS senderId,
                r.recipient.id AS recipientId
            FROM ConnectionRequest r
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
