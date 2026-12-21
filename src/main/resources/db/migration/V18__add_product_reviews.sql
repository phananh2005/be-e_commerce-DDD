-- Đánh giá sản phẩm: mỗi khách hàng chỉ được đánh giá 1 lần / 1 sản phẩm
CREATE TABLE product_reviews (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid        BINARY(16) NOT NULL,
    product_id  BIGINT NOT NULL,
    user_id     BIGINT NOT NULL,
    rating      INT NOT NULL,
    comment     TEXT,
    version     BIGINT NOT NULL DEFAULT 0,
    created_by  VARCHAR(100),
    created_at  DATETIME,
    modified_by VARCHAR(100),
    modified_at DATETIME,
    CONSTRAINT uk_product_reviews_uuid UNIQUE (uuid),
    CONSTRAINT uk_product_reviews_user_product UNIQUE (user_id, product_id),
    CONSTRAINT chk_product_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    KEY idx_product_reviews_product_created_at (product_id, created_at),
    CONSTRAINT fk_product_reviews_product FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_product_reviews_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Tổng hợp điểm sao lưu trực tiếp trên products để luồng CDC (binlog -> RabbitMQ -> Elasticsearch) tự đồng bộ.
-- rating_sum + review_count là nguồn sự thật; average_rating là giá trị dẫn xuất để ES lọc/sắp xếp.
ALTER TABLE products
    ADD COLUMN rating_sum BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN review_count INT NOT NULL DEFAULT 0,
    ADD COLUMN average_rating DECIMAL(3,2) NOT NULL DEFAULT 0.00;
