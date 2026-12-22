-- Banner ở trang chủ. end_at NULL = không hết hạn.
CREATE TABLE banners (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid          BINARY(16) NOT NULL,
    title         VARCHAR(150) NOT NULL,
    image_url     VARCHAR(500) NOT NULL,
    link_url      VARCHAR(500),
    display_order INT NOT NULL DEFAULT 0,
    start_at      DATETIME NOT NULL,
    end_at        DATETIME,
    is_enabled    BIT(1) NOT NULL DEFAULT 1,
    created_by    VARCHAR(100),
    created_at    DATETIME,
    modified_by   VARCHAR(100),
    modified_at   DATETIME,
    CONSTRAINT uk_banners_uuid UNIQUE (uuid),
    CONSTRAINT chk_banners_period CHECK (end_at IS NULL OR end_at > start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3 banner trước đây viết cứng ở frontend (ảnh nằm trong thư mục public/banners của frontend).
INSERT INTO banners (uuid, title, image_url, link_url, display_order, start_at, created_by, created_at, modified_by, modified_at) VALUES
    (UUID_TO_BIN(UUID()), 'Khuyến mãi đặc biệt', '/banners/khuyen-mai.webp', NULL, 1, '2026-01-01 00:00:00', 'SYSTEM', NOW(), 'SYSTEM', NOW()),
    (UUID_TO_BIN(UUID()), 'Sản phẩm mới mỗi ngày', '/banners/san-pham-moi.webp', NULL, 2, '2026-01-01 00:00:00', 'SYSTEM', NOW(), 'SYSTEM', NOW()),
    (UUID_TO_BIN(UUID()), 'Giao hàng nhanh', '/banners/giao-hang-nhanh.webp', '/orders', 3, '2026-01-01 00:00:00', 'SYSTEM', NOW(), 'SYSTEM', NOW());
