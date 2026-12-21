package com.phananh.e_commerce.product.application.service;

import com.phananh.e_commerce.product.application.dto.response.internal.ProductInfoResponse;

public interface ProductInternalService {
    ProductInfoResponse getProductInfoByVariantId(Long variantId);
    Integer getStockQuantityByVariantId(Long variantId);
    Long getVariantIdByUuid(String variantUuid);
    long countProducts();
    Long getProductIdByUuid(String productUuid);
    java.util.List<Long> getVariantIdsByProductId(Long productId);
    void applyRatingChange(Long productId, long ratingSumDelta, int reviewCountDelta);
    /** variantId -> product brief; unknown variant ids are left out. */
    java.util.Map<Long, com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse> getProductBriefsByVariantIds(java.util.Collection<Long> variantIds);
    /** productId -> product brief; unknown product ids are left out. */
    java.util.Map<Long, com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse> getProductBriefsByIds(java.util.Collection<Long> productIds);
}
