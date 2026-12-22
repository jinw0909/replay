package com.replay.domain.coaching.repository;

import com.replay.domain.coaching.entity.CoachingRelationship;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CoachingRelationshipRepository
        extends JpaRepository<CoachingRelationship, Long> {

    boolean existsByStudent_IdAndEndedAtIsNull(Long studentId);

    boolean existsByConnection_IdAndEndedAtIsNull(Long connectionId);

    List<CoachingRelationship>
    findAllByConnection_IdAndEndedAtIsNull(Long connectionId);

    @EntityGraph(attributePaths = {"coach", "student"})
    Optional<CoachingRelationship>
    findByStudent_IdAndEndedAtIsNull(Long studentId);

    @EntityGraph(attributePaths = {"coach", "student"})
    List<CoachingRelationship>
    findAllByCoach_IdAndEndedAtIsNullOrderByStartedAtDesc(Long coachId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM CoachingRelationship r
            WHERE r.id = :id
            """)
    Optional<CoachingRelationship> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
            SELECT r.connection.id
            FROM CoachingRelationship r
            WHERE r.id = :id
              AND (
                  r.coach.id = :userId
                  OR r.student.id = :userId
              )
            """)
    Optional<Long> findConnectionId(
            @Param("id") Long id,
            @Param("userId") Long userId
    );
}
