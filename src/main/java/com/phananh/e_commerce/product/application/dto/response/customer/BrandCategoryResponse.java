package com.phananh.e_commerce.product.application.dto.response.customer;

import java.util.UUID;

/** The brand has at least one product on sale in the category. */
public record BrandCategoryResponse(UUID brandUuid, UUID categoryUuid) {
}
