package com.phananh.e_commerce.seed;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Shape of {@code classpath:seed/demo-catalog.json}. */
public record DemoCatalog(List<CategoryData> categories,
                          List<BrandData> brands,
                          List<ProductData> products) {

    public record CategoryData(String name, String description, String imageUrl) {
    }

    public record BrandData(String name, String description) {
    }

    public record ProductData(String name,
                              String brand,
                              String category,
                              String description,
                              String status,
                              String thumbnail,
                              List<String> images,
                              List<VariantData> variants) {
    }

    /** attributes: attribute name -> value, e.g. {"Màu sắc": "Đen", "Dung lượng": "128GB"}. */
    public record VariantData(Map<String, String> attributes, BigDecimal price, int stock) {
    }
}
