package com.phananh.e_commerce.review.domain.model;

import com.phananh.e_commerce.core.domain.model.entity.BaseEntity;
import com.phananh.e_commerce.core.util.NumberUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "product_reviews")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductReview extends BaseEntity {

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false)
    private UUID uuid;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Version
    private Long version;

    public static ProductReview create(Long productId, Long userId, Integer rating, String comment) {
        if (NumberUtils.isNullOrNegative(productId)) throw new IllegalArgumentException("Product id must be a positive number");
        if (NumberUtils.isNullOrNegative(userId)) throw new IllegalArgumentException("User id must be a positive number");
        validateRating(rating);
        return ProductReview.builder()
                .productId(productId)
                .userId(userId)
                .rating(rating)
                .comment(normalizeComment(comment))
                .build();
    }

    public void update(Integer rating, String comment) {
        validateRating(rating);
        this.rating = rating;
        this.comment = normalizeComment(comment);
    }

    private static void validateRating(Integer rating) {
        if (rating == null || rating < MIN_RATING || rating > MAX_RATING) {
            throw new IllegalArgumentException("Rating must be between " + MIN_RATING + " and " + MAX_RATING);
        }
    }

    private static String normalizeComment(String comment) {
        return StringUtils.isBlank(comment) ? null : comment.trim();
    }

    @PrePersist
    public void generateUuid() {
        if (this.uuid == null) {
            this.uuid = UUID.randomUUID();
        }
    }
}
