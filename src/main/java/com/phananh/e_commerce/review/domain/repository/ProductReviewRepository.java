package com.phananh.e_commerce.review.domain.repository;

import com.phananh.e_commerce.review.domain.model.ProductReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface ProductReviewRepository {
    ProductReview saveAndFlush(ProductReview review);
    Optional<ProductReview> findByUserIdAndProductId(Long userId, Long productId);
    boolean existsByUserIdAndProductId(Long userId, Long productId);
    Page<ProductReview> findByProductId(Long productId, Integer rating, Pageable pageable);
    Page<ProductReview> findByUserId(Long userId, Pageable pageable);
    List<Long> findReviewedProductIds(Long userId);
}
