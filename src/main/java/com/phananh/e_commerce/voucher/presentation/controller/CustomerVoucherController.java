package com.phananh.e_commerce.voucher.presentation.controller;

import com.phananh.e_commerce.voucher.application.dto.response.CustomerVoucherResponse;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import com.phananh.e_commerce.voucher.application.service.VoucherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/vouchers")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Voucher", description = "Mã giảm giá cho khách hàng")
public class CustomerVoucherController {

    VoucherService voucherService;

    @Operation(summary = "Voucher có thể dùng", description = "Các voucher còn hiệu lực, còn lượt với khách hiện tại. orderAmount là tiền hàng (chưa gồm phí vận chuyển), chỉ dùng để hiển thị mức giảm.")
    @GetMapping
    public ResponseEntity<ApiResponse<List<CustomerVoucherResponse>>> getAvailable(@RequestParam(required = false) BigDecimal orderAmount) {
        return ResponseEntity.ok(ApiResponse.<List<CustomerVoucherResponse>>builder()
                .result(voucherService.getAvailable(orderAmount))
                .message("Get vouchers successfully")
                .build());
    }
}
