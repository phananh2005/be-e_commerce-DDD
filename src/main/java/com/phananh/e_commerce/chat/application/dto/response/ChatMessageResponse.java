package com.phananh.e_commerce.chat.application.dto.response;

import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;

import java.time.LocalDateTime;

/**
 * @param senderName username of the sender; null for staff messages when the reader is the customer
 * @param product    product to show right before this message, or null
 */
public record ChatMessageResponse(
        String uuid,
        ChatSender sender,
        String senderName,
        String content,
        ChatProductResponse product,
        LocalDateTime createdAt) {

    public record ChatProductResponse(String productUuid, String productName, String avatarUrl) {
    }
}
