package com.replay.domain.coaching.repository;

import com.replay.domain.coaching.entity.CoachingRequest;
import com.replay.domain.coaching.entity.CoachingRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CoachingRequestRepository
        extends JpaRepository<CoachingRequest, Long> {

    Optional<CoachingRequest> findByRosterConnection_IdAndStatus(
            Long rosterConnectionId,
            CoachingRequestStatus status
    );

    boolean existsByRosterConnection_IdAndStatus(
            Long rosterConnectionId,
            CoachingRequestStatus status
    );

    List<CoachingRequest> findAllByRosterConnection_IdAndStatus(
            Long rosterConnectionId,
            CoachingRequestStatus status
    );

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<CoachingRequest>
    findAllByRecipient_IdAndStatusOrderByCreatedAtDesc(
            Long recipientId,
            CoachingRequestStatus status
    );

    @EntityGraph(attributePaths = {"sender", "recipient"})
    List<CoachingRequest>
    findAllBySender_IdAndStatusOrderByCreatedAtDesc(
            Long senderId,
            CoachingRequestStatus status
    );

    long countByRecipient_IdAndStatus(
            Long recipientId,
            CoachingRequestStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM CoachingRequest r
            WHERE r.id = :id
            """)
    Optional<CoachingRequest> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT r.rosterConnection.id
            FROM CoachingRequest r
            WHERE r.id = :id
              AND (
                  r.sender.id = :playerId
                  OR r.recipient.id = :playerId
              )
            """)
    Optional<Long> findRosterConnectionId(
            @Param("id") Long id,
            @Param("playerId") Long playerId
    );
}
