package com.phananh.e_commerce.voucher.application.dto.command;

import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record VoucherCommand(
        String description,
        VoucherType type,
        BigDecimal value,
        BigDecimal maxDiscount,
        BigDecimal minOrderValue,
        Integer usageLimit,
        Integer perUserLimit,
        LocalDateTime startAt,
        LocalDateTime endAt) {
}
