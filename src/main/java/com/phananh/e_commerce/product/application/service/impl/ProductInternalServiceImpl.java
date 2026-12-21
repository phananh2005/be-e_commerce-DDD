package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductInfoResponse;
import com.phananh.e_commerce.product.application.mapper.ProductInternalMapper;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.product.domain.model.Product;
import com.phananh.e_commerce.product.domain.model.ProductVariant;
import com.phananh.e_commerce.product.domain.repository.ProductRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProductInternalServiceImpl implements ProductInternalService {

    ProductRepository productRepository;
    ProductInternalMapper mapper;

    @Override
    @Transactional(readOnly = true)
    public ProductInfoResponse getProductInfoByVariantId(Long variantId) {
        Product product = productRepository.findByProductVariants_Id(variantId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));
        return mapper.toResponse(product, variantId);
    }

    @Override
    @Transactional(readOnly = true)
    public Integer getStockQuantityByVariantId(Long variantId) {
        ProductVariant productVariant = productRepository.getVariantById(variantId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND));
        return productVariant.getStockQuantity();
    }

    @Override
    @Transactional(readOnly = true)
    public Long getVariantIdByUuid(String variantUuid) {
        ProductVariant productVariant = productRepository.getVariantByUuid(variantUuid)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND));
        return productVariant.getId();
    }

    @Override
    @Transactional(readOnly = true)
    public long countProducts() {
        return productRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public Long getProductIdByUuid(String productUuid) {
        return productRepository.getProductByUuid(productUuid)
                .map(Product::getId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> getVariantIdsByProductId(Long productId) {
        // Lấy cả biến thể đã ngừng bán: khách có thể đã mua trước khi biến thể bị ẩn
        return productRepository.getVariantsByProductId(productId).stream()
                .map(ProductVariant::getId)
                .toList();
    }

    @Override
    @Transactional
    public void applyRatingChange(Long productId, long ratingSumDelta, int reviewCountDelta) {
        if (ratingSumDelta == 0 && reviewCountDelta == 0) return;
        if (productRepository.applyRatingChange(productId, ratingSumDelta, reviewCountDelta) == 0) {
            throw new AppException(ErrorCode.PRODUCT_NOT_FOUND);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ProductBriefResponse> getProductBriefsByVariantIds(Collection<Long> variantIds) {
        Map<Long, ProductBriefResponse> result = new HashMap<>();
        if (variantIds == null || variantIds.isEmpty()) return result;
        Map<Long, ProductBriefResponse> byProduct = new HashMap<>();
        for (ProductVariant variant : productRepository.getVariantsByIds(variantIds)) {
            Product product = variant.getProduct();
            result.put(variant.getId(), byProduct.computeIfAbsent(product.getId(), id -> toBrief(product)));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ProductBriefResponse> getProductBriefsByIds(Collection<Long> productIds) {
        Map<Long, ProductBriefResponse> result = new HashMap<>();
        if (productIds == null || productIds.isEmpty()) return result;
        for (Product product : productRepository.getProductsByIds(productIds)) {
            result.put(product.getId(), toBrief(product));
        }
        return result;
    }

    private static ProductBriefResponse toBrief(Product product) {
        return new ProductBriefResponse(product.getId(),
                product.getUuid() != null ? product.getUuid().toString() : null,
                product.getName(),
                product.getAvatarUrl());
    }
}
