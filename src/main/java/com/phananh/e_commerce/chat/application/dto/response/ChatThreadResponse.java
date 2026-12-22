package com.phananh.e_commerce.chat.application.dto.response;

import java.util.List;

/**
 * @param messages           oldest first
 * @param hasMore            there are older messages than the first one here
 * @param unreadCount        messages from the other side not read yet
 * @param currentProductUuid product being discussed; sending it again does not show it again
 */
public record ChatThreadResponse(
        List<ChatMessageResponse> messages,
        boolean hasMore,
        long unreadCount,
        String currentProductUuid) {
}
