package com.phananh.e_commerce.chat.application.dto.response;

import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;

import java.time.LocalDateTime;
import java.util.UUID;

/** A row of the shop's inbox. */
public record ConversationSummaryResponse(
        UUID conversationUuid,
        UUID customerUuid,
        String username,
        String fullName,
        String avatarUrl,
        String lastMessage,
        ChatSender lastSender,
        LocalDateTime lastMessageAt,
        long unreadCount) {
}
