package com.phananh.e_commerce.review.application.dto.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MyProductReviewResponse {
    /** Khách đã có đơn DELIVERED chứa sản phẩm này */
    private boolean hasDeliveredOrder;
    /** Được phép tạo đánh giá mới (đã nhận hàng và chưa đánh giá) */
    private boolean canReview;
    /** Đánh giá hiện tại của khách, null nếu chưa đánh giá */
    private ProductReviewResponse review;
}
