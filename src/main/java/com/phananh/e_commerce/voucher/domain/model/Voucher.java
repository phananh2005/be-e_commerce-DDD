package com.phananh.e_commerce.voucher.domain.model;

import com.phananh.e_commerce.core.domain.model.entity.BaseEntity;
import com.phananh.e_commerce.core.util.NumberUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.voucher.application.dto.command.VoucherCommand;
import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Entity
@Table(name = "vouchers")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Voucher extends BaseEntity {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false, updatable = false)
    private UUID uuid;

    @Column(nullable = false, unique = true, updatable = false, length = 50)
    private String code;

    @Column(length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VoucherType type;

    @Column(name = "`value`", nullable = false, precision = 19, scale = 2)
    private BigDecimal value;

    @Column(name = "max_discount", precision = 19, scale = 2)
    private BigDecimal maxDiscount;

    @Column(name = "min_order_value", nullable = false, precision = 19, scale = 2)
    private BigDecimal minOrderValue;

    @Column(name = "usage_limit", nullable = false)
    private Integer usageLimit;

    @Column(name = "used_count", nullable = false)
    @Builder.Default
    private Integer usedCount = 0;

    @Column(name = "per_user_limit", nullable = false)
    private Integer perUserLimit;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime startAt;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime endAt;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    public static String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase(Locale.ROOT);
    }

    public static Voucher create(String code, VoucherCommand command) {
        if (StringUtils.isBlank(code)) throw new IllegalArgumentException("Voucher code must not be blank");
        Voucher voucher = Voucher.builder().uuid(UUID.randomUUID()).code(normalizeCode(code)).build();
        voucher.update(command);
        return voucher;
    }

    /** The code never changes: placed orders refer to it. */
    public void update(VoucherCommand c) {
        if (c.type() == null) throw new IllegalArgumentException("Voucher type must not be null");
        if (c.value() == null || c.value().signum() <= 0) throw new IllegalArgumentException("Value must be positive");
        if (c.type() == VoucherType.PERCENT && c.value().compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Percent must not exceed 100");
        }
        if (c.maxDiscount() != null && c.maxDiscount().signum() <= 0) {
            throw new IllegalArgumentException("Max discount must be positive");
        }
        if (NumberUtils.isNullOrNegative(c.minOrderValue())) throw new IllegalArgumentException("Min order value must be >= 0");
        if (c.usageLimit() == null || c.usageLimit() < 1 || c.usageLimit() < usedCount) {
            throw new IllegalArgumentException("Usage limit must be >= 1 and not below the used count");
        }
        if (c.perUserLimit() == null || c.perUserLimit() < 1) throw new IllegalArgumentException("Per user limit must be >= 1");
        if (c.startAt() == null || c.endAt() == null || !c.endAt().isAfter(c.startAt())) {
            throw new IllegalArgumentException("End time must be after start time");
        }
        this.description = StringUtils.isBlank(c.description()) ? null : c.description().trim();
        this.type = c.type();
        this.value = c.value();
        this.maxDiscount = c.type() == VoucherType.PERCENT ? c.maxDiscount() : null;
        this.minOrderValue = c.minOrderValue();
        this.usageLimit = c.usageLimit();
        this.perUserLimit = c.perUserLimit();
        this.startAt = c.startAt();
        this.endAt = c.endAt();
    }

    public void enable() {
        this.isEnabled = true;
    }

    public void disable() {
        this.isEnabled = false;
    }

    public boolean isActiveAt(LocalDateTime now) {
        return isEnabled && !now.isBefore(startAt) && now.isBefore(endAt);
    }

    public boolean isUsedUp() {
        return usedCount >= usageLimit;
    }

    public boolean meetsMinimum(BigDecimal orderAmount) {
        return orderAmount.compareTo(minOrderValue) >= 0;
    }

    /** Rounded down to whole VND and never more than the order amount. */
    public BigDecimal discountFor(BigDecimal orderAmount) {
        BigDecimal discount = value;
        if (type == VoucherType.PERCENT) {
            discount = orderAmount.multiply(value).divide(HUNDRED, 0, RoundingMode.DOWN);
            if (maxDiscount != null) discount = discount.min(maxDiscount);
        }
        return discount.min(orderAmount);
    }

    public void consume() {
        if (isUsedUp()) throw new IllegalStateException("Voucher has been used up");
        usedCount++;
    }

    public void giveBack() {
        if (usedCount > 0) usedCount--;
    }
}
