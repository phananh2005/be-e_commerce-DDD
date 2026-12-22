package com.phananh.e_commerce.voucher.presentation.controller;

import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.voucher.application.dto.response.ManagementVoucherResponse;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherCreateRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherRequest;
import com.phananh.e_commerce.voucher.presentation.dto.request.VoucherSearchRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import com.phananh.e_commerce.voucher.application.service.VoucherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/management/vouchers")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Quản trị - Voucher", description = "API quản trị mã giảm giá")
public class ManagementVoucherController {

    VoucherService voucherService;

    @Operation(summary = "Tìm kiếm voucher", description = "Tìm theo mã và trạng thái, có phân trang")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<ManagementVoucherResponse>>> search(@Valid @ModelAttribute VoucherSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<ManagementVoucherResponse>>builder()
                .result(voucherService.search(request))
                .message("Get vouchers successfully")
                .build());
    }

    @Operation(summary = "Tạo voucher")
    @PostMapping
    @Idempotent
    public ResponseEntity<?> create(@Valid @RequestBody VoucherCreateRequest request) {
        voucherService.create(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cập nhật voucher", description = "Không đổi được mã. usageLimit không được nhỏ hơn số lượt đã dùng.")
    @PutMapping("/{uuid}")
    public ResponseEntity<?> update(@PathVariable String uuid, @Valid @RequestBody VoucherRequest request) {
        voucherService.update(uuid, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bật/tắt voucher", description = "status: ACTIVE hoặc INACTIVE")
    @PatchMapping("/{uuid}/{status}")
    public ResponseEntity<?> updateStatus(@PathVariable String uuid, @PathVariable String status) {
        voucherService.updateStatus(uuid, status);
        return ResponseEntity.noContent().build();
    }
}
