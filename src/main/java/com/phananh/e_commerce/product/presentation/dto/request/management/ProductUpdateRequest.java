package com.phananh.e_commerce.product.presentation.dto.request.management;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
public class ProductUpdateRequest {

    @JsonIgnore
    @Deprecated
    private Long productId;

    @NotNull(message = "Product uuid is required")
    private String productUuid;

    private String name;

    private String description;

    private String categoryUuid;

    private String brandUuid;

    private String productAvatarUrl;

    @Valid
    private List<VariantUpdateRequest> existVariants;

    @Valid
    private List<VariantCreateRequest> newVariants;

    @Data
    public static class VariantUpdateRequest {
        @JsonIgnore
        @Deprecated
        private Long variantId;

        @NotNull(message = "Variant uuid is required")
        private String variantUuid;

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.0", message = "Price must be >= 0")
        private BigDecimal price;

        @NotNull(message = "Stock quantity is required")
        @PositiveOrZero(message = "Stock quantity must be >= 0")
        private Integer stockQuantity;

        private String status;

        /**
         * URL of the image already uploaded to Cloudinary. If null -> keep existing image.
         * If empty string ("") -> remove existing image.
         */
        private String variantAvatarUrl;

        private Map<String, String> attributes;

        @JsonIgnore
        @Deprecated
        private List<Long> variantDetailImageIdsToDelete;

        private List<String> variantDetailImageUuidsToDelete;

        private List<String> variantDetailImageUrlsToAdd;
    }

    @Data
    public static class VariantCreateRequest {
        @NotBlank(message = "SKU code is required")
        private String skuCode;

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.0", message = "Price must be >= 0")
        private BigDecimal price;

        @NotNull(message = "Stock quantity is required")
        @PositiveOrZero(message = "Stock quantity must be >= 0")
        private Integer stockQuantity;

        private String variantAvatarUrl;

        private List<String> variantDetailImageUrls;

        private Map<String, String> attributes;
    }
}


