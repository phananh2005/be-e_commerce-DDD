package com.phananh.e_commerce.banner.presentation.controller;

import com.phananh.e_commerce.banner.application.dto.response.ManagementBannerResponse;
import com.phananh.e_commerce.banner.application.service.BannerService;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerRequest;
import com.phananh.e_commerce.banner.presentation.dto.request.BannerSearchRequest;
import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/management/banners")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Quản trị - Banner", description = "API quản trị banner trang chủ")
public class ManagementBannerController {

    BannerService bannerService;

    @Operation(summary = "Tìm kiếm banner", description = "Tìm theo tiêu đề và trạng thái, sắp theo thứ tự hiển thị")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<ManagementBannerResponse>>> search(@Valid @ModelAttribute BannerSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<ManagementBannerResponse>>builder()
                .result(bannerService.search(request))
                .message("Get banners successfully")
                .build());
    }

    @Operation(summary = "Đăng banner", description = "Yêu cầu header Idempotency-Key")
    @PostMapping
    @Idempotent
    public ResponseEntity<?> create(@Valid @RequestBody BannerRequest request) {
        bannerService.create(request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cập nhật banner")
    @PutMapping("/{uuid}")
    public ResponseEntity<?> update(@PathVariable String uuid, @Valid @RequestBody BannerRequest request) {
        bannerService.update(uuid, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Bật/tắt banner", description = "status: ACTIVE hoặc INACTIVE")
    @PatchMapping("/{uuid}/{status}")
    public ResponseEntity<?> updateStatus(@PathVariable String uuid, @PathVariable String status) {
        bannerService.updateStatus(uuid, status);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Xóa banner")
    @DeleteMapping("/{uuid}")
    public ResponseEntity<?> delete(@PathVariable String uuid) {
        bannerService.delete(uuid);
        return ResponseEntity.noContent().build();
    }
}
