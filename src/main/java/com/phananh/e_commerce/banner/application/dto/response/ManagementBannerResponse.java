package com.phananh.e_commerce.banner.application.dto.response;

import java.time.LocalDateTime;

public record ManagementBannerResponse(
        String uuid,
        String title,
        String imageUrl,
        String linkUrl,
        Integer displayOrder,
        LocalDateTime startAt,
        LocalDateTime endAt,
        Boolean isEnabled,
        String createdBy,
        LocalDateTime createdAt,
        String modifiedBy,
        LocalDateTime modifiedAt) {
}
