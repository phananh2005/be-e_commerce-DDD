package com.phananh.e_commerce.voucher.application.mapper;

import com.phananh.e_commerce.voucher.application.dto.command.VoucherCommand;
import com.phananh.e_commerce.voucher.application.dto.response.CustomerVoucherResponse;
import com.phananh.e_commerce.voucher.application.dto.response.ManagementVoucherResponse;
import com.phananh.e_commerce.voucher.domain.model.Voucher;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherRequest;
import org.mapstruct.Mapper;

import java.math.BigDecimal;

@Mapper(componentModel = "spring")
public interface VoucherMapper {
    ManagementVoucherResponse toManagementResponse(Voucher voucher);

    VoucherCommand toCommand(VoucherRequest request);

    default CustomerVoucherResponse toCustomerResponse(Voucher voucher, BigDecimal orderAmount) {
        boolean eligible = voucher.meetsMinimum(orderAmount);
        return CustomerVoucherResponse.builder()
                .code(voucher.getCode())
                .description(voucher.getDescription())
                .type(voucher.getType())
                .value(voucher.getValue())
                .maxDiscount(voucher.getMaxDiscount())
                .minOrderValue(voucher.getMinOrderValue())
                .endAt(voucher.getEndAt())
                .eligible(eligible)
                .discountAmount(eligible ? voucher.discountFor(orderAmount) : BigDecimal.ZERO)
                .build();
    }
}
