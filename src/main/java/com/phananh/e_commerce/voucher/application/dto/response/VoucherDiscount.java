package com.phananh.e_commerce.voucher.application.dto.response;

import java.math.BigDecimal;

/** Result of applying a voucher to an order amount. */
public record VoucherDiscount(String code, BigDecimal discountAmount) {
}
