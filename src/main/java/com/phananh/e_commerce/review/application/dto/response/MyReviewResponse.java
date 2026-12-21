package com.phananh.e_commerce.review.application.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** A review written by the current customer, with the product it belongs to. */
@Data
@Builder
public class MyReviewResponse {
    private String reviewUuid;
    private Integer rating;
    private String comment;
    private LocalDateTime createdAt;
    private LocalDateTime modifiedAt;
    private String productUuid;
    private String productName;
    private String avatarUrl;
}
