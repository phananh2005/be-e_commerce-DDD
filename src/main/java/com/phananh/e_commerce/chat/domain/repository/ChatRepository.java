package com.phananh.e_commerce.chat.domain.repository;

import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.domain.model.ChatConversation;
import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatRepository {
    /** Safe to call from concurrent requests of the same customer. */
    void createConversationIfAbsent(Long customerId);
    Optional<ChatConversation> findByCustomerId(Long customerId);
    Optional<ChatConversation> findByCustomerIdForUpdate(Long customerId);
    Optional<ChatConversation> findByUuid(UUID uuid);
    Optional<ChatConversation> findByUuidForUpdate(UUID uuid);
    /** Latest message first */
    Page<ConversationSummaryResponse> searchConversations(String keyword, boolean unreadOnly, Pageable pageable);
    long countConversationsUnreadByStaff();

    ChatMessage saveMessage(ChatMessage message);
    Optional<ChatMessage> findMessage(Long conversationId, UUID messageUuid);
    /** Newest first; beforeId null means from the latest message */
    List<ChatMessage> findMessages(Long conversationId, Long beforeId, int limit);
    long countMessagesAfter(Long conversationId, ChatSender sender, Long messageId);
}
