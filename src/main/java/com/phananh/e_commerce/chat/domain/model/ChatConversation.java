package com.phananh.e_commerce.chat.domain.model;

import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Objects;
import java.util.UUID;

/** One per customer. Rows are created by {@code ChatRepository#createConversationIfAbsent}. */
@Entity
@Table(name = "chat_conversations")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatConversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false, updatable = false)
    private UUID uuid;

    @Column(name = "customer_id", unique = true, nullable = false, updatable = false)
    private Long customerId;

    @Column(name = "last_message_id", nullable = false)
    private Long lastMessageId;

    @Column(name = "current_product_id")
    private Long currentProductId;

    @Column(name = "customer_last_read_message_id", nullable = false)
    private Long customerLastReadMessageId;

    @Column(name = "staff_last_read_message_id", nullable = false)
    private Long staffLastReadMessageId;

    /**
     * Makes this the product being discussed.
     * @return the product to show before the message, or null if it is already the one being discussed
     */
    public Long discuss(Long productId) {
        if (productId == null || Objects.equals(productId, currentProductId)) return null;
        this.currentProductId = productId;
        return productId;
    }

    public void recordMessage(ChatMessage message) {
        this.lastMessageId = message.getId();
    }

    public Long lastReadMessageId(ChatSender reader) {
        return reader == ChatSender.CUSTOMER ? customerLastReadMessageId : staffLastReadMessageId;
    }

    /** @return false when the reader had already read up to this message */
    public boolean markRead(ChatSender reader, Long messageId) {
        if (messageId <= lastReadMessageId(reader)) return false;
        if (reader == ChatSender.CUSTOMER) this.customerLastReadMessageId = messageId;
        else this.staffLastReadMessageId = messageId;
        return true;
    }
}
