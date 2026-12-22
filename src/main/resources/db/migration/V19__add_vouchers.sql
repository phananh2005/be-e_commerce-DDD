-- Mã giảm giá. Giảm trên tiền hàng, không giảm phí vận chuyển.
CREATE TABLE vouchers (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid            BINARY(16) NOT NULL,
    code            VARCHAR(50) NOT NULL,
    description     VARCHAR(255),
    type            ENUM('PERCENT','FIXED') NOT NULL,
    value           DECIMAL(19,2) NOT NULL,
    max_discount    DECIMAL(19,2),
    min_order_value DECIMAL(19,2) NOT NULL DEFAULT 0,
    usage_limit     INT NOT NULL,
    used_count      INT NOT NULL DEFAULT 0,
    per_user_limit  INT NOT NULL DEFAULT 1,
    start_at        DATETIME NOT NULL,
    end_at          DATETIME NOT NULL,
    is_enabled      BIT(1) NOT NULL DEFAULT 1,
    created_by      VARCHAR(100),
    created_at      DATETIME,
    modified_by     VARCHAR(100),
    modified_at     DATETIME,
    CONSTRAINT uk_vouchers_uuid UNIQUE (uuid),
    CONSTRAINT uk_vouchers_code UNIQUE (code),
    CONSTRAINT chk_vouchers_used_count CHECK (used_count BETWEEN 0 AND usage_limit),
    CONSTRAINT chk_vouchers_period CHECK (end_at > start_at),
    KEY idx_vouchers_enabled_end_at (is_enabled, end_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Mỗi đơn dùng tối đa 1 voucher. Dòng này bị xóa khi đơn bị hủy (trả lại lượt dùng).
CREATE TABLE voucher_usages (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    voucher_id      BIGINT NOT NULL,
    user_id         BIGINT NOT NULL,
    order_id        BIGINT NOT NULL,
    discount_amount DECIMAL(19,2) NOT NULL,
    used_at         DATETIME NOT NULL,
    CONSTRAINT uk_voucher_usages_order UNIQUE (order_id),
    KEY idx_voucher_usages_voucher_user (voucher_id, user_id),
    CONSTRAINT fk_voucher_usages_voucher FOREIGN KEY (voucher_id) REFERENCES vouchers(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_voucher_usages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_voucher_usages_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- total_price vẫn là tiền hàng trước giảm; số phải trả = total_price + shipping_fee - discount_amount.
ALTER TABLE orders
    ADD COLUMN voucher_code VARCHAR(50),
    ADD COLUMN discount_amount DECIMAL(19,2) NOT NULL DEFAULT 0;
