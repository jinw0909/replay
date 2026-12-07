package com.replay.domain.connection.repository;

import com.replay.domain.connection.entity.ConnectionStatus;
import com.replay.domain.connection.entity.ConnectionType;
import com.replay.domain.connection.entity.UserConnection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserConnectionRepository extends JpaRepository<UserConnection, Long> {

    Optional<UserConnection> findByStudent_IdAndConnectedUser_Id(
            Long studentId,
            Long connectedUserId
    );

    @EntityGraph(attributePaths = {"connectedUser"})
    Optional<UserConnection> findByStudent_IdAndTypeAndStatus(
            Long studentId,
            ConnectionType type,
            ConnectionStatus status
    );

    boolean existsByStudent_IdAndTypeAndStatus(
            Long studentId,
            ConnectionType type,
            ConnectionStatus status
    );

    @EntityGraph(attributePaths = {"connectedUser"})
    List<UserConnection> findAllByStudent_IdAndStatusOrderByConnectedAtDesc(
            Long studentId,
            ConnectionStatus status
    );

    @EntityGraph(attributePaths = {"student"})
    List<UserConnection> findAllByConnectedUser_IdAndTypeAndStatusOrderByConnectedAtDesc(
            Long connectedUserId,
            ConnectionType type,
            ConnectionStatus status
    );

    boolean existsByStudent_IdAndConnectedUser_IdAndTypeAndStatus(
            Long studentId,
            Long connectedUserId,
            ConnectionType type,
            ConnectionStatus status
    );

    @EntityGraph(attributePaths = {"student"})
    List<UserConnection>
    findAllByConnectedUser_IdAndStatusOrderByConnectedAtDesc(
            Long connectedUserId,
            ConnectionStatus status
    );

    @Query("""
        select
            c.student.id as studentId,
            c.connectedUser.id as connectedUserId
        from UserConnection c
        where c.id = :id
        and (
            c.student.id = :userId
            or c.connectedUser.id = :userId
        )
        """)
    Optional<ConnectionParticipantIds> findParticipantIds(
            @Param("id") Long id,
            @Param("userId") Long userId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select c
        from UserConnection c
        where c.id = :id
        """)
    Optional<UserConnection> findByIdForUpdate(
            @Param("id") Long id
    );


    interface ConnectionParticipantIds {

        Long getStudentId();

        Long getConnectedUserId();

    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT c
    FROM UserConnection c
    WHERE c.id IN (:connectionIds)
      AND c.student.id = :studentId
      AND c.status = :status
    ORDER BY c.id
    """)
    List<UserConnection> findActiveConnectionsForUpdate(
            @Param("connectionIds") List<Long> connectionIds,
            @Param("studentId") Long studentId,
            @Param("status") ConnectionStatus status
    );








}
