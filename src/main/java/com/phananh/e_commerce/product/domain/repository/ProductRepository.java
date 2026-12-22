package com.phananh.e_commerce.product.domain.repository;

import com.phananh.e_commerce.product.application.dto.query.ProductSearchQuery;
import com.phananh.e_commerce.product.application.dto.query.ManagementProductSearchQuery;
import com.phananh.e_commerce.product.application.dto.response.customer.BrandCategoryResponse;
import com.phananh.e_commerce.product.domain.model.*;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {
    Page<Product> getProductsActiveBySearch(ProductSearchQuery productSearchQuery);
    Optional<Product> getProductById(Long id);
    Optional<Product> getProductByUuid(String uuid);
    Page<Product> getAllProductsBySearch(ManagementProductSearchQuery productSearchQuery);
    List<ProductVariant> getVariantsByProductId(Long productId);
    Optional<ProductVariant> getVariantById(Long id);
    Optional<ProductVariant> getVariantByUuid(String uuid);
    Optional<ProductAttribute> getProductAttributesByName(String name);
    List<VariantImage> getVariantImagesById(List<Long> id);
    List<VariantImage> getVariantImagesByUuid(List<String> uuids);
    void save(Product product);
    void save(AttributeValue attributeValue);
    void save(ProductVariant variant);
    long count();

    Optional<Product> findByProductVariants_Id(Long variantId);

    int applyRatingChange(Long productId, long ratingSumDelta, int reviewCountDelta);

    List<ProductVariant> getVariantsByIds(java.util.Collection<Long> variantIds);

    /** Distinct pairs over products on sale */
    List<BrandCategoryResponse> getBrandCategoriesOnSale();

    List<Product> getProductsByIds(java.util.Collection<Long> productIds);
}

