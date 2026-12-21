package com.phananh.e_commerce.review.presentation.controller;

import com.phananh.e_commerce.core.infrastructure.annotation.Idempotent;
import com.phananh.e_commerce.core.presentation.dto.response.ApiResponse;
import com.phananh.e_commerce.review.application.dto.response.MyProductReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.MyReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.PendingReviewResponse;
import com.phananh.e_commerce.review.presentation.dto.request.ReviewPageRequest;
import com.phananh.e_commerce.review.application.dto.response.ProductReviewResponse;
import com.phananh.e_commerce.review.application.service.ProductReviewService;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewRequest;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewSearchRequest;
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
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(name = "Đánh giá sản phẩm", description = "Xem và viết đánh giá (số sao + bình luận) cho sản phẩm")
public class CustomerReviewController {

    ProductReviewService productReviewService;

    @Operation(summary = "Danh sách đánh giá của sản phẩm", description = "Public. Lọc theo số sao, phân trang, sắp xếp theo createdAt | rating")
    @GetMapping("/product/{productUuid}/reviews")
    public ResponseEntity<ApiResponse<Page<ProductReviewResponse>>> getReviewsByProduct(
            @PathVariable String productUuid,
            @ModelAttribute @Valid ProductReviewSearchRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<ProductReviewResponse>>builder()
                .message("Get product reviews successfully")
                .result(productReviewService.getReviewsByProduct(productUuid, request))
                .build());
    }

    @Operation(summary = "Danh sách đánh giá của tôi", description = "Các đánh giá khách đã viết, kèm thông tin sản phẩm, mới sửa gần nhất trước")
    @GetMapping("/reviews/me")
    public ResponseEntity<ApiResponse<Page<MyReviewResponse>>> getMyReviews(@ModelAttribute @Valid ReviewPageRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<MyReviewResponse>>builder()
                .message("Get my reviews successfully")
                .result(productReviewService.getMyReviews(request))
                .build());
    }

    @Operation(summary = "Sản phẩm chờ đánh giá", description = "Sản phẩm trong đơn DELIVERED mà khách chưa đánh giá, giao gần nhất trước")
    @GetMapping("/reviews/pending")
    public ResponseEntity<ApiResponse<Page<PendingReviewResponse>>> getPendingReviews(@ModelAttribute @Valid ReviewPageRequest request) {
        return ResponseEntity.ok(ApiResponse.<Page<PendingReviewResponse>>builder()
                .message("Get pending reviews successfully")
                .result(productReviewService.getPendingReviews(request))
                .build());
    }

    @Operation(summary = "Đánh giá của tôi cho sản phẩm", description = "Trả về đánh giá hiện tại và quyền được đánh giá (chỉ khi đã có đơn DELIVERED chứa sản phẩm)")
    @GetMapping("/reviews/product/{productUuid}/me")
    public ResponseEntity<ApiResponse<MyProductReviewResponse>> getMyReview(@PathVariable String productUuid) {
        return ResponseEntity.ok(ApiResponse.<MyProductReviewResponse>builder()
                .message("Get my review successfully")
                .result(productReviewService.getMyReview(productUuid))
                .build());
    }

    @Operation(summary = "Viết đánh giá", description = "Mỗi khách 1 đánh giá / sản phẩm, chỉ khi đã có đơn DELIVERED. Yêu cầu header Idempotency-Key")
    @PostMapping("/reviews/product/{productUuid}")
    @Idempotent
    public ResponseEntity<?> createReview(
            @PathVariable String productUuid,
            @RequestBody @Valid ProductReviewRequest request) {
        productReviewService.createReview(productUuid, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Sửa đánh giá của tôi", description = "Cập nhật số sao và bình luận")
    @PutMapping("/reviews/product/{productUuid}")
    public ResponseEntity<ApiResponse<ProductReviewResponse>> updateReview(
            @PathVariable String productUuid,
            @RequestBody @Valid ProductReviewRequest request) {
        return ResponseEntity.ok(ApiResponse.<ProductReviewResponse>builder()
                .message("Update review successfully")
                .result(productReviewService.updateReview(productUuid, request))
                .build());
    }
}
