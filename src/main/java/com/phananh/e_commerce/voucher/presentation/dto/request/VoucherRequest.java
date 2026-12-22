package com.phananh.e_commerce.voucher.presentation.dto.request;

import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class VoucherRequest {
    @Size(max = 255, message = "Description must be at most 255 characters")
    private String description;

    @NotNull(message = "Type is required")
    private VoucherType type;

    @NotNull(message = "Value is required")
    @Positive(message = "Value must be > 0")
    private BigDecimal value;

    @Positive(message = "Max discount must be > 0")
    private BigDecimal maxDiscount;

    @NotNull(message = "Min order value is required")
    @PositiveOrZero(message = "Min order value must be >= 0")
    private BigDecimal minOrderValue;

    @NotNull(message = "Usage limit is required")
    @Min(value = 1, message = "Usage limit must be >= 1")
    private Integer usageLimit;

    @NotNull(message = "Per user limit is required")
    @Min(value = 1, message = "Per user limit must be >= 1")
    private Integer perUserLimit;

    @NotNull(message = "Start time is required")
    private LocalDateTime startAt;

    @NotNull(message = "End time is required")
    private LocalDateTime endAt;
}
