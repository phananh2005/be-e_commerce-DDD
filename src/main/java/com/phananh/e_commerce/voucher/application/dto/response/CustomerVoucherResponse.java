package com.phananh.e_commerce.voucher.application.dto.response;

import com.phananh.e_commerce.voucher.domain.model.enums.VoucherType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class CustomerVoucherResponse {
    private String code;
    private String description;
    private VoucherType type;
    private BigDecimal value;
    private BigDecimal maxDiscount;
    private BigDecimal minOrderValue;
    private LocalDateTime endAt;
    /** Đơn đã đạt giá trị tối thiểu */
    private boolean eligible;
    /** Số tiền giảm với orderAmount đã gửi; 0 nếu chưa đủ điều kiện */
    private BigDecimal discountAmount;
}
