package com.phananh.e_commerce.product.application.dto.response.internal;

/** Minimal product data other contexts need to show a product (name, link, image). */
public record ProductBriefResponse(Long productId, String productUuid, String productName, String avatarUrl) {
}
