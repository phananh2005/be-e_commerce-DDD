package com.phananh.e_commerce.review.application.service;

import com.phananh.e_commerce.review.application.dto.response.MyProductReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.MyReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.PendingReviewResponse;
import com.phananh.e_commerce.review.presentation.dto.request.ReviewPageRequest;
import com.phananh.e_commerce.review.application.dto.response.ProductReviewResponse;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewRequest;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewSearchRequest;
import org.springframework.data.domain.Page;

public interface ProductReviewService {
    Page<ProductReviewResponse> getReviewsByProduct(String productUuid, ProductReviewSearchRequest request);
    MyProductReviewResponse getMyReview(String productUuid);
    void createReview(String productUuid, ProductReviewRequest request);
    ProductReviewResponse updateReview(String productUuid, ProductReviewRequest request);
    Page<MyReviewResponse> getMyReviews(ReviewPageRequest request);
    Page<PendingReviewResponse> getPendingReviews(ReviewPageRequest request);
}
