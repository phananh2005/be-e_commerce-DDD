package com.phananh.e_commerce.voucher.application.service;

import com.phananh.e_commerce.voucher.application.dto.response.CustomerVoucherResponse;
import com.phananh.e_commerce.voucher.application.dto.response.ManagementVoucherResponse;
import com.phananh.e_commerce.voucher.application.dto.response.VoucherDiscount;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherCreateRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherSearchRequest;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.util.List;

public interface VoucherService {
    Page<ManagementVoucherResponse> search(VoucherSearchRequest request);
    void create(VoucherCreateRequest request);
    void update(String uuid, VoucherRequest request);
    void updateStatus(String uuid, String status);

    /** Vouchers the current customer can still use; those below the minimum order value are flagged, not hidden. */
    List<CustomerVoucherResponse> getAvailable(BigDecimal orderAmount);

    /** Checks the voucher and computes the discount without using it. */
    VoucherDiscount quote(String code, Long userId, BigDecimal orderAmount);

    /** Uses the voucher for an order. Must run inside the checkout transaction. */
    VoucherDiscount redeem(String code, Long userId, Long orderId, BigDecimal orderAmount);

    /** Gives the use back when the order is cancelled. Does nothing if the order had no voucher. */
    void release(Long orderId);
}
