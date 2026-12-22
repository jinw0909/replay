package com.replay.domain.message.repository;

import com.replay.domain.message.entity.Conversation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository
        extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByConnection_Id(
            Long connectionId
    );

    @EntityGraph(attributePaths = {
            "connection",
            "connection.userLow",
            "connection.userHigh"
    })
    @Query("""
            SELECT c
            FROM Conversation c
            WHERE c.type = com.replay.domain.message.entity.ConversationType.DIRECT
            AND (
                c.connection.userLow.id = :userId
                OR c.connection.userHigh.id = :userId
            )
            AND c.lastMessageAt IS NOT NULL
            ORDER BY c.lastMessageAt DESC, c.id DESC
            """)
    List<Conversation> findAllByParticipant(
            @Param("userId") Long userId
    );

    @Query("""
            SELECT c
            FROM Conversation c
            WHERE c.id = :conversationId
            AND c.type = com.replay.domain.message.entity.ConversationType.DIRECT
            AND (
                c.connection.userLow.id = :userId
                OR c.connection.userHigh.id = :userId
            )
            """)
    Optional<Conversation> findByIdAndParticipant(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );
}
