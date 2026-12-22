package com.phananh.e_commerce.product.presentation.controller;

import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductDetailResponse;
import com.phananh.e_commerce.product.application.dto.response.customer.ProductSummaryResponse;
import com.phananh.e_commerce.product.application.service.CustomerProductService;
import com.phananh.e_commerce.product.presentation.dto.request.customer.CustomerProductSearchRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Sản phẩm (customer)", description = "API khách hàng cho sản phẩm")
public class CustomerProductController {

    CustomerProductService customerProductService;

    @Operation(summary = "Tìm kiếm sản phẩm", description = "Tìm kiếm và phân trang danh sách sản phẩm đang bán")
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<Page<ProductSummaryResponse>>> getProductsActiveBySearch(@ModelAttribute @Valid CustomerProductSearchRequest customerProductSearchRequest) {
        Page<ProductSummaryResponse> productSummaryResponses = customerProductService.getProductsActiveBySearch(customerProductSearchRequest);
        ApiResponse<Page<ProductSummaryResponse>> response = ApiResponse.<Page<ProductSummaryResponse>>builder()
                .message("Get list product successfully")
                .result(productSummaryResponses)
                .build();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Cặp thương hiệu - danh mục có sản phẩm đang bán",
            description = "Dùng để ẩn các lựa chọn lọc không có sản phẩm")
    @GetMapping("/search/brand-categories")
    public ResponseEntity<ApiResponse<List<BrandCategoryResponse>>> getBrandCategoriesOnSale() {
        return ResponseEntity.ok(ApiResponse.<List<BrandCategoryResponse>>builder()
                .message("Get brand categories successfully")
                .result(customerProductService.getBrandCategoriesOnSale())
                .build());
    }

    @Operation(summary = "Gợi ý sản phẩm tương tự",
            description = "Dùng Elasticsearch more_like_this trên tên + mô tả, ưu tiên cùng danh mục/thương hiệu. size: 1-20, mặc định 8")
    @GetMapping("/product/{uuid}/similar")
    public ResponseEntity<ApiResponse<List<ProductSummaryResponse>>> getSimilarProducts(
            @PathVariable String uuid,
            @RequestParam(required = false) Integer size) {
        return ResponseEntity.ok(ApiResponse.<List<ProductSummaryResponse>>builder()
                .message("Get similar products successfully")
                .result(customerProductService.getSimilarProducts(uuid, size))
                .build());
    }

    @Operation(summary = "Lấy chi tiết sản phẩm", description = "Lấy thông tin chi tiết của một sản phẩm theo ID bao gồm các biến thể")
    @GetMapping("/product/{uuid}")
    public ResponseEntity<ApiResponse<ProductDetailResponse>> getProductById(@PathVariable String uuid) {
        ProductDetailResponse product = customerProductService.getProductById(uuid);
        ApiResponse<ProductDetailResponse> response = ApiResponse.<ProductDetailResponse>builder()
                .message("Get product successfully")
                .result(product)
                .build();
        return ResponseEntity.ok(response);
    }
}

