package com.phananh.e_commerce.review.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.review.domain.model.ProductReview;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SpringDataProductReviewRepository extends JpaRepository<ProductReview, Long> {
    Optional<ProductReview> findByUserIdAndProductId(Long userId, Long productId);
    boolean existsByUserIdAndProductId(Long userId, Long productId);
    Page<ProductReview> findByProductId(Long productId, Pageable pageable);
    Page<ProductReview> findByProductIdAndRating(Long productId, Integer rating, Pageable pageable);
    Page<ProductReview> findByUserId(Long userId, Pageable pageable);

    @Query("select r.productId from ProductReview r where r.userId = :userId")
    List<Long> findProductIdsByUserId(@Param("userId") Long userId);
}
