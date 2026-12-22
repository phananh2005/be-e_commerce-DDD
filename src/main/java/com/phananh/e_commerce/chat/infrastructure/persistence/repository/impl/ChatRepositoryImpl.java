package com.phananh.e_commerce.chat.infrastructure.persistence.repository.impl;

import com.phananh.e_commerce.chat.application.dto.response.ConversationSummaryResponse;
import com.phananh.e_commerce.chat.domain.model.ChatConversation;
import com.phananh.e_commerce.chat.domain.model.ChatMessage;
import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import com.phananh.e_commerce.chat.domain.repository.ChatRepository;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata.SpringDataChatConversationRepository;
import com.phananh.e_commerce.chat.infrastructure.persistence.repository.springdata.SpringDataChatMessageRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ChatRepositoryImpl implements ChatRepository {

    SpringDataChatConversationRepository conversations;
    SpringDataChatMessageRepository messages;

    @Override
    public void createConversationIfAbsent(Long customerId) {
        if (!conversations.existsByCustomerId(customerId)) conversations.insertIgnore(UUID.randomUUID(), customerId);
    }

    @Override
    public Optional<ChatConversation> findByCustomerId(Long customerId) {
        return conversations.findByCustomerId(customerId);
    }

    @Override
    public Optional<ChatConversation> findByCustomerIdForUpdate(Long customerId) {
        return conversations.findByCustomerIdForUpdate(customerId);
    }

    @Override
    public Optional<ChatConversation> findByUuid(UUID uuid) {
        return conversations.findByUuid(uuid);
    }

    @Override
    public Optional<ChatConversation> findByUuidForUpdate(UUID uuid) {
        return conversations.findByUuidForUpdate(uuid);
    }

    @Override
    public Page<ConversationSummaryResponse> searchConversations(String keyword, boolean unreadOnly, Pageable pageable) {
        return conversations.search(keyword, unreadOnly, pageable);
    }

    @Override
    public long countConversationsUnreadByStaff() {
        return conversations.countUnreadByStaff();
    }

    @Override
    public ChatMessage saveMessage(ChatMessage message) {
        return messages.save(message);
    }

    @Override
    public Optional<ChatMessage> findMessage(Long conversationId, UUID messageUuid) {
        return messages.findByConversationIdAndUuid(conversationId, messageUuid);
    }

    @Override
    public List<ChatMessage> findMessages(Long conversationId, Long beforeId, int limit) {
        return messages.findPage(conversationId, beforeId, Limit.of(limit));
    }

    @Override
    public long countMessagesAfter(Long conversationId, ChatSender sender, Long messageId) {
        return messages.countByConversationIdAndSenderAndIdGreaterThan(conversationId, sender, messageId);
    }
}
