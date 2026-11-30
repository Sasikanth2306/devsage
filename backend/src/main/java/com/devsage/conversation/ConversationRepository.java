package com.devsage.conversation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);
    Optional<Conversation> findByIdAndOwnerId(Long id, Long ownerId);
}
