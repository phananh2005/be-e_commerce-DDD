package com.phananh.e_commerce.review.application.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProductReviewResponse {
    private String reviewUuid;
    private Integer rating;
    private String comment;
    private String reviewerName;
    private String reviewerAvatarUrl;
    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
}
