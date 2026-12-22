package com.replay.domain.message.repository;

import com.replay.domain.message.entity.ConversationReadState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConversationReadStateRepository
        extends JpaRepository<ConversationReadState, Long> {

    Optional<ConversationReadState>
        findByConversation_IdAndUser_Id(
                Long conversationId,
                Long userId
        );
}
