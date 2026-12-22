-- Mỗi khách có một cuộc trò chuyện với shop; mọi admin dùng chung hộp thư.
CREATE TABLE chat_conversations (
    id                            BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid                          BINARY(16) NOT NULL,
    customer_id                   BIGINT NOT NULL,
    last_message_id               BIGINT NOT NULL DEFAULT 0,
    -- Sản phẩm đang được tư vấn: tin nhắn tiếp theo về cùng sản phẩm không cần đính kèm lại.
    current_product_id            BIGINT,
    customer_last_read_message_id BIGINT NOT NULL DEFAULT 0,
    staff_last_read_message_id    BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_chat_conversations_uuid UNIQUE (uuid),
    CONSTRAINT uk_chat_conversations_customer UNIQUE (customer_id),
    KEY idx_chat_conversations_last_message (last_message_id),
    CONSTRAINT fk_chat_conversations_customer FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_chat_conversations_product FOREIGN KEY (current_product_id) REFERENCES products(id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- product_id: sản phẩm hiển thị ngay trước tin nhắn này.
CREATE TABLE chat_messages (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid            BINARY(16) NOT NULL,
    conversation_id BIGINT NOT NULL,
    sender          ENUM('CUSTOMER','STAFF') NOT NULL,
    content         TEXT NOT NULL,
    product_id      BIGINT,
    created_by      VARCHAR(100),
    created_at      DATETIME,
    modified_by     VARCHAR(100),
    modified_at     DATETIME,
    CONSTRAINT uk_chat_messages_uuid UNIQUE (uuid),
    KEY idx_chat_messages_conversation (conversation_id, id),
    CONSTRAINT fk_chat_messages_conversation FOREIGN KEY (conversation_id) REFERENCES chat_conversations(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_chat_messages_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
