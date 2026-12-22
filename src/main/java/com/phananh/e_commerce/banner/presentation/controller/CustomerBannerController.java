package com.phananh.e_commerce.banner.presentation.controller;

import com.phananh.e_commerce.banner.application.dto.response.BannerResponse;
import com.phananh.e_commerce.banner.application.service.BannerService;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/banners")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Banner", description = "Banner ở trang chủ")
public class CustomerBannerController {

    BannerService bannerService;

    @Operation(summary = "Banner đang hiển thị", description = "Public. Đang bật và trong thời gian đăng, theo thứ tự hiển thị")
    @GetMapping
    public ResponseEntity<ApiResponse<List<BannerResponse>>> getVisible() {
        return ResponseEntity.ok(ApiResponse.<List<BannerResponse>>builder()
                .result(bannerService.getVisible())
                .message("Get banners successfully")
                .build());
    }
}
