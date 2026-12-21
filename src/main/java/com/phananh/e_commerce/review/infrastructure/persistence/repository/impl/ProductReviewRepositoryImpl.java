package com.phananh.e_commerce.review.infrastructure.persistence.repository.impl;

import com.phananh.e_commerce.review.domain.model.ProductReview;
import com.phananh.e_commerce.review.domain.repository.ProductReviewRepository;
import com.phananh.e_commerce.review.infrastructure.persistence.repository.springdata.SpringDataProductReviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
@FieldDefaults(level = lombok.AccessLevel.PRIVATE, makeFinal = true)
public class ProductReviewRepositoryImpl implements ProductReviewRepository {

    SpringDataProductReviewRepository springDataProductReviewRepository;

    @Override
    public ProductReview saveAndFlush(ProductReview review) {
        return springDataProductReviewRepository.saveAndFlush(review);
    }

    @Override
    public Optional<ProductReview> findByUserIdAndProductId(Long userId, Long productId) {
        return springDataProductReviewRepository.findByUserIdAndProductId(userId, productId);
    }

    @Override
    public boolean existsByUserIdAndProductId(Long userId, Long productId) {
        return springDataProductReviewRepository.existsByUserIdAndProductId(userId, productId);
    }

    @Override
    public Page<ProductReview> findByProductId(Long productId, Integer rating, Pageable pageable) {
        if (rating == null) {
            return springDataProductReviewRepository.findByProductId(productId, pageable);
        }
        return springDataProductReviewRepository.findByProductIdAndRating(productId, rating, pageable);
    }

    @Override
    public Page<ProductReview> findByUserId(Long userId, Pageable pageable) {
        return springDataProductReviewRepository.findByUserId(userId, pageable);
    }

    @Override
    public List<Long> findReviewedProductIds(Long userId) {
        return springDataProductReviewRepository.findProductIdsByUserId(userId);
    }
}
