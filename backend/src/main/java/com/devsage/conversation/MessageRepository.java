package com.devsage.conversation;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    @EntityGraph(attributePaths = "sources")
    List<Message> findByConversationIdOrderByCreatedAtAscIdAsc(Long conversationId);

    List<Message> findByConversationIdOrderByCreatedAtDescIdDesc(Long conversationId, Limit limit);

    long countByRole(Message.Role role);

    @Query("select count(m) from Message m where m.role = com.devsage.conversation.Message.Role.ASSISTANT and m.grounded = true")
    long countGrounded();
}
