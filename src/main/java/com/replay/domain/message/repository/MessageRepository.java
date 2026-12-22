package com.replay.domain.message.repository;

import com.replay.domain.message.entity.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageRepository
        extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversation_IdOrderByIdDesc(
            Long conversationId,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "sender")
    List<Message> findByConversation_IdAndIdLessThanOrderByIdDesc(
            Long conversationId,
            Long beforeId,
            Pageable pageable
    );

    Optional<Message> findFirstByConversation_IdOrderByIdDesc(
            Long conversationId
    );

    boolean existsByIdAndConversation_Id(
            Long messageId,
            Long conversationId
    );

    @Query("""
            SELECT COUNT(m)
            FROM Message m
            WHERE m.conversation.id = :conversationId
            AND m.sender.id <> :userId
            AND NOT EXISTS (
                SELECT r.id
                FROM ConversationReadState r
                WHERE r.conversation.id = m.conversation.id
                AND r.user.id = :userId
                AND r.lastReadMessageId >= m.id
            )
            """)
    long countUnreadInConversation(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );

    @Query("""
            SELECT COUNT(m)
            FROM Message m
            WHERE m.conversation.type =
                com.replay.domain.message.entity.ConversationType.DIRECT
            AND (
                m.conversation.connection.userLow.id = :userId
                OR m.conversation.connection.userHigh.id = :userId
            )
            AND m.sender.id <> :userId
            AND NOT EXISTS (
                SELECT r.id
                FROM ConversationReadState r
                WHERE r.conversation.id = m.conversation.id
                AND r.user.id = :userId
                AND r.lastReadMessageId >= m.id
            )
            """)
    long countUnreadByUserId(
            @Param("userId") Long userId
    );

    Optional<Message> findByIdAndConversation_Id(
            Long messageId,
            Long conversationId
    );
}
