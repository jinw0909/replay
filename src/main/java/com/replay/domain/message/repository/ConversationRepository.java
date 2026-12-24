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

    Optional<Conversation> findByRosterConnection_Id(
            Long rosterConnectionId
    );

    @EntityGraph(attributePaths = {
            "rosterConnection",
            "rosterConnection.playerLow",
            "rosterConnection.playerHigh"
    })
    @Query("""
            SELECT c
            FROM Conversation c
            WHERE c.type = com.replay.domain.message.entity.ConversationType.DIRECT
            AND (
                c.rosterConnection.playerLow.id = :playerId
                OR c.rosterConnection.playerHigh.id = :playerId
            )
            AND c.lastMessageAt IS NOT NULL
            ORDER BY c.lastMessageAt DESC, c.id DESC
            """)
    List<Conversation> findAllByParticipant(
            @Param("playerId") Long playerId
    );

    @Query("""
            SELECT c
            FROM Conversation c
            WHERE c.id = :conversationId
            AND c.type = com.replay.domain.message.entity.ConversationType.DIRECT
            AND (
                c.rosterConnection.playerLow.id = :playerId
                OR c.rosterConnection.playerHigh.id = :playerId
            )
            """)
    Optional<Conversation> findByIdAndParticipant(
            @Param("conversationId") Long conversationId,
            @Param("playerId") Long playerId
    );
}
