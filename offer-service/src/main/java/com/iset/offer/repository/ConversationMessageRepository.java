package com.iset.offer.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.iset.offer.entity.ConversationMessage;

public interface ConversationMessageRepository
        extends JpaRepository<ConversationMessage, UUID> {

    List<ConversationMessage> findByInterventionIdOrderBySentAtAsc(UUID interventionId);
}
