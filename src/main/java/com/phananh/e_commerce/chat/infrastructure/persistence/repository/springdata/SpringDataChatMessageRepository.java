package com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    Optional<ChatMessage> findByConversationIdAndUuid(Long conversationId, UUID uuid);

    @Query("""
            select m from ChatMessage m
            where m.conversationId = :conversationId and (:beforeId is null or m.id < :beforeId)
            order by m.id desc
            """)
    List<ChatMessage> findPage(@Param("conversationId") Long conversationId, @Param("beforeId") Long beforeId, Limit limit);

    long countByConversationIdAndSenderAndIdGreaterThan(Long conversationId, ChatSender sender, Long id);
}
