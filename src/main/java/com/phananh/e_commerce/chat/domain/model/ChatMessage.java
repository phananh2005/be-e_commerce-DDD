package com.phananh.e_commerce.chat.domain.model;

import com.phananh.e_commerce.chat.domain.model.enums.ChatSender;
import com.phananh.e_commerce.core.domain.model.entity.BaseEntity;
import com.phananh.e_commerce.core.util.StringUtils;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Never edited. {@code createdBy} is the username of the sender. */
@Entity
@Table(name = "chat_messages")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessage extends BaseEntity {

    public static final int MAX_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false, updatable = false)
    private UUID uuid;

    @Column(name = "conversation_id", nullable = false, updatable = false)
    private Long conversationId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private ChatSender sender;

    @Column(nullable = false, updatable = false, columnDefinition = "TEXT")
    private String content;

    /** Product shown right before this message */
    @Column(name = "product_id", updatable = false)
    private Long productId;

    public static ChatMessage create(Long conversationId, ChatSender sender, String content, Long productId) {
        if (StringUtils.isBlank(content)) throw new IllegalArgumentException("Message must not be blank");
        String text = content.trim();
        if (text.length() > MAX_LENGTH) throw new IllegalArgumentException("Message is too long");
        return ChatMessage.builder()
                .uuid(UUID.randomUUID())
                .conversationId(conversationId)
                .sender(sender)
                .content(text)
                .productId(productId)
                .build();
    }
}
