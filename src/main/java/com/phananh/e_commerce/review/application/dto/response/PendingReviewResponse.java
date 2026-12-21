package com.phananh.e_commerce.review.application.dto.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** A product the current customer received (DELIVERED order) but has not reviewed yet. */
@Data
@Builder
public class PendingReviewResponse {
    private String productUuid;
    private String productName;
    private String avatarUrl;
    /** The most recent delivered order containing the product. */
    private String orderUuid;
    private LocalDateTime deliveredAt;
}
