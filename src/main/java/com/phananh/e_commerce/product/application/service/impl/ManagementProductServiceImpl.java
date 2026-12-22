package com.phananh.e_commerce.product.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.infrastructure.service.CloudinaryService;
import com.phananh.e_commerce.core.util.ListUtils;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.product.application.dto.command.ProductCreateCommand;
import com.phananh.e_commerce.product.application.dto.command.ProductVariantCreateCommand;
import com.phananh.e_commerce.product.application.dto.query.ManagementProductSearchQuery;
import com.phananh.e_commerce.product.application.dto.response.management.ProductDetailResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductSummaryResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductVariantResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductVariantsSummaryResponseForManagement;
import com.phananh.e_commerce.product.application.mapper.ManagementProductMapper;
import com.phananh.e_commerce.product.application.service.ManagementProductService;
import com.phananh.e_commerce.product.domain.model.*;
import com.phananh.e_commerce.product.domain.model.enums.ProductStatus;
import com.phananh.e_commerce.product.domain.model.enums.VariantStatus;
import com.phananh.e_commerce.product.domain.repository.ProductRepository;
import com.phananh.e_commerce.product.presentation.dto.request.management.ManagementProductSearchRequest;
import com.phananh.e_commerce.product.presentation.dto.request.management.ProductCreateRequest;
import com.phananh.e_commerce.product.presentation.dto.request.management.ProductUpdateRequest;
import com.phananh.e_commerce.product.presentation.dto.request.management.ProductVariantCreateRequest;
import com.phananh.e_commerce.productcatalog.application.service.BrandService;
import com.phananh.e_commerce.productcatalog.application.service.CategoryService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
public class ManagementProductServiceImpl implements ManagementProductService {

    ProductRepository productRepository;
    ManagementProductMapper managementProductMapper;
    CloudinaryService cloudinaryService;
    BrandService brandService;
    CategoryService categoryService;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductSummaryResponseForManagement> getAllProductsBySearch(ManagementProductSearchRequest managementProductSearchRequest) {
        int page = PageUtils.getPageNumber(managementProductSearchRequest.getPage());
        int size = PageUtils.getPageSize(managementProductSearchRequest.getSize());
        String sortBy = PageUtils.getSortBy(managementProductSearchRequest.getSortBy());
        String sortType = PageUtils.getSortType(managementProductSearchRequest.getSortType());
        Pageable pageable = PageRequest.of(page, size,
                Sort.by(Sort.Direction.fromString(sortType), sortBy));

        ManagementProductSearchQuery query = ManagementProductSearchQuery.builder()
                .productSearch(managementProductSearchRequest.getProductSearch() == null || managementProductSearchRequest.getProductSearch().isBlank() ? null : managementProductSearchRequest.getProductSearch().trim())
                .categoryIds(toIds(managementProductSearchRequest.getCategoryUuids(), categoryService::getCategoryIdByUuid))
                .brandIds(toIds(managementProductSearchRequest.getBrandUuids(), brandService::getBrandIdByUuid))
                .status(managementProductSearchRequest.getStatus())
                .pageable(pageable)
                .build();

        return productRepository.getAllProductsBySearch(query)
                .map(managementProductMapper::toManagementProductResponse);
    }

    private static List<Long> toIds(List<String> uuids, Function<String, Long> toId) {
        return uuids == null ? null : uuids.stream().map(toId).filter(Objects::nonNull).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDetailResponseForManagement getManagementProductById(String uuid) {
        Product product = productRepository.getProductByUuid(uuid).orElseThrow(
                () -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        ProductDetailResponseForManagement response = managementProductMapper.toManagementProductDetailResponse(product);
        response.setCategoryUuid(categoryService.getCategoryUuidById(product.getCategoryId()));
        response.setBrandUuid(brandService.getBrandUuidById(product.getBrandId()));
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductVariantResponseForManagement> getManagementProductVariantsByProductId(String uuid) {
        Product product = productRepository.getProductByUuid(uuid).orElseThrow(
                () -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        return productRepository.getVariantsByProductId(product.getId()).stream()
                .map(managementProductMapper::toManagementProductVariantResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductVariantsSummaryResponseForManagement getManagementProductVariantsSummaryByProductId(String uuid) {
        Product product = productRepository.getProductByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        List<ProductVariantsSummaryResponseForManagement.Variant> variants = productRepository.getVariantsByProductId(product.getId()).stream()
                .map(managementProductMapper::toManagementProductVariantSummary)
                .toList();

        ProductVariantsSummaryResponseForManagement response = new ProductVariantsSummaryResponseForManagement();
        response.setProductUuid(product.getUuid().toString());
        response.setVariants(variants);
        return response;
    }

    @Override
    @Transactional
    public void createProduct(ProductCreateRequest request) {
        Set<ProductVariant> variants = new HashSet<>();

        String requestedStatus = request.getProductStatus();
        String status = "DRAFT";

        if (requestedStatus != null && !requestedStatus.isBlank()) {
            try {
                ProductStatus.valueOf(requestedStatus.toUpperCase());
                status = requestedStatus.toUpperCase();
            } catch (IllegalArgumentException e) {
                throw new AppException(ErrorCode.INVALID_PRODUCT_STATUS);
            }
        }

        ProductCreateCommand productCreateCommand = ProductCreateCommand.builder()
                .name(request.getName())
                .description(request.getDescription())
                .avatarUrl(request.getProductAvatarUrl())
                .categoryId(categoryService.getCategoryIdByUuid(request.getCategoryUuid()))
                .brandId(brandService.getBrandIdByUuid(request.getBrandUuid()))
                .productStatus(status)
                .variants(variants)
                .build();

        Product product = Product.create(productCreateCommand);

        if (!ListUtils.isNullOrEmpty(request.getVariants())) {
            for (ProductCreateRequest.VariantCreateRequest variantRequest : request.getVariants()) {
                Set<VariantImage> images = new HashSet<>();
                Set<AttributeValue> attributeValues = new HashSet<>();
                ProductVariantCreateCommand variantCreateCommand = ProductVariantCreateCommand.builder()
                        .product(product)
                        .skuCode(variantRequest.getSkuCode())
                        .price(variantRequest.getPrice())
                        .stockQuantity(variantRequest.getStockQuantity())
                        .images(images)
                        .attributeValues(attributeValues)
                        .build();
                ProductVariant variant = ProductVariant.create(variantCreateCommand);

                if (!StringUtils.isBlank(variantRequest.getVariantAvatarUrl())) {
                    images.add(VariantImage.create(variant, variantRequest.getVariantAvatarUrl(), true));
                }

                if (!ListUtils.isNullOrEmpty(variantRequest.getVariantDetailImageUrls())) {
                     for (String imageUrl : variantRequest.getVariantDetailImageUrls()) {
                         if (!StringUtils.isBlank(imageUrl)) {
                             images.add(VariantImage.create(variant, imageUrl, false));
                         }
                     }
                 }

                if (variantRequest.getAttributes() != null && !variantRequest.getAttributes().isEmpty()) {
                    attributeValues.addAll(getAttributeValues(variantRequest.getAttributes()));
                }

                variants.add(variant);
            }
        }

        productRepository.save(product);
    }

    private Set<AttributeValue> getAttributeValues(Map<String, String> attributesValues) {
        Set<AttributeValue> attributeValues = new HashSet<>();
        for (Map.Entry<String, String> attribute : attributesValues.entrySet()) {
            String name = attribute.getKey();
            String value = attribute.getValue();

            Optional<ProductAttribute> productAttributeOpt = productRepository.getProductAttributesByName(name);
            AttributeValue attributeValue;
            if (productAttributeOpt.isPresent()) {
                ProductAttribute productAttribute = productAttributeOpt.get();
                Set<AttributeValue> existingValues = productAttribute.getAttributeValues();
                attributeValue = existingValues.stream()
                        .filter(v -> v.getValue().equals(value))
                        .findFirst()
                        .orElseGet(() -> {
                            AttributeValue newValue = AttributeValue.create(value, productAttribute);
                            productRepository.save(newValue);
                            return newValue;
                        });
            } else {
                // Handle the case where the attribute doesn't exist
                ProductAttribute productAttribute = ProductAttribute.builder()
                        .name(name)
                        .build();

                attributeValue = AttributeValue.create(value, productAttribute);
                productRepository.save(attributeValue);
            }

            attributeValues.add(attributeValue);
        }
        return attributeValues;
    }

    @Override
    @Transactional
    public void updateProduct(ProductUpdateRequest productUpdateRequest) {
        Product product = productRepository.getProductByUuid(productUpdateRequest.getProductUuid())
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        product.updateName(productUpdateRequest.getName());
        product.updateDescription(productUpdateRequest.getDescription());
        product.updateCategoryId(categoryService.getCategoryIdByUuid(productUpdateRequest.getCategoryUuid()));
        product.updateBrandId(brandService.getBrandIdByUuid(productUpdateRequest.getBrandUuid()));

        // Update image handling using imageUrl semantics:
        // - imageUrl == null => keep existing image
        // - imageUrl is non-empty => set this new URL
        // - imageUrl is empty string ("") => remove existing image
        if (productUpdateRequest.getProductAvatarUrl() != null) {
            if (productUpdateRequest.getProductAvatarUrl().isBlank()) product.removeAvatarUrl();
            else product.updateAvatarUrl(productUpdateRequest.getProductAvatarUrl());
        }

        // Update variants
         if (!ListUtils.isNullOrEmpty(productUpdateRequest.getExistVariants())) {
             for (ProductUpdateRequest.VariantUpdateRequest variantRequest : productUpdateRequest.getExistVariants()) {
                try {
                    ProductVariant variant = productRepository.getVariantByUuid(variantRequest.getVariantUuid())
                            .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND));

                    // Update variant basic info
                    variant.updatePrice(variantRequest.getPrice());
                    variant.updateStockQuantity(variantRequest.getStockQuantity());

                    if (!StringUtils.isBlank(variantRequest.getStatus())) {
                        try {
                            variant.updateStatus(VariantStatus.valueOf(variantRequest.getStatus().trim().toUpperCase()));
                        } catch (IllegalArgumentException ex) {
                            throw new AppException(ErrorCode.INVALID_REQUEST);
                        }
                    }

                    // Handle avatar URL update
                    // - imageUrl == null => keep existing image
                    // - imageUrl is non-empty => set this new URL
                    // - imageUrl is empty string ("") => remove existing image
                    if (variantRequest.getVariantAvatarUrl() != null) {
                        if (variantRequest.getVariantAvatarUrl().isBlank()) variant.removeAvatar();
                        else
                            variant.updateAvatar(VariantImage.create(variant, variantRequest.getVariantAvatarUrl(), true));
                    }

                    // Delete images by ID
                     if (!ListUtils.isNullOrEmpty(variantRequest.getVariantDetailImageUuidsToDelete())) {
                         List<VariantImage> variantImages = productRepository
                                 .getVariantImagesByUuid(variantRequest.getVariantDetailImageUuidsToDelete());
                         variant.removeListImages(variantImages);

                         List<String> imageUrls = variantImages.stream().map(VariantImage::getImageUrl).toList();
                         for (String url : imageUrls) cloudinaryService.deleteFileByUrl(url);
                     }

                    // Add new gallery images
                     if (!ListUtils.isNullOrEmpty(variantRequest.getVariantDetailImageUrlsToAdd())) {
                         variant.addListImage(variantRequest.getVariantDetailImageUrlsToAdd().stream()
                                 .filter(url -> !StringUtils.isBlank(url))
                                 .map(url -> VariantImage.create(variant, url, false))
                                 .toList());
                     }

                    // Update variant attributes
                    if (variantRequest.getAttributes() != null && !variantRequest.getAttributes().isEmpty()) {
                        variant.updateAttributeValues(getAttributeValues(variantRequest.getAttributes()));
                    }

                } catch (ObjectOptimisticLockingFailureException e) {
                    throw new AppException(ErrorCode.CONCURRENT_UPDATE_ERROR);
                }
            }
        }

        if (!ListUtils.isNullOrEmpty(productUpdateRequest.getNewVariants())) {
            for (ProductUpdateRequest.VariantCreateRequest newVariantRequest : productUpdateRequest.getNewVariants()) {
                Set<VariantImage> images = new HashSet<>();
                Set<AttributeValue> attributeValues = new HashSet<>();

                ProductVariantCreateCommand variantCreateCommand = ProductVariantCreateCommand.builder()
                        .product(product)
                        .skuCode(newVariantRequest.getSkuCode())
                        .price(newVariantRequest.getPrice())
                        .stockQuantity(newVariantRequest.getStockQuantity())
                        .images(images)
                        .attributeValues(attributeValues)
                        .build();

                ProductVariant variant = ProductVariant.create(variantCreateCommand);

                if (!StringUtils.isBlank(newVariantRequest.getVariantAvatarUrl())) {
                    images.add(VariantImage.create(variant, newVariantRequest.getVariantAvatarUrl(), true));
                }

                if (!ListUtils.isNullOrEmpty(newVariantRequest.getVariantDetailImageUrls())) {
                     for (String imageUrl : newVariantRequest.getVariantDetailImageUrls()) {
                         if (!StringUtils.isBlank(imageUrl)) {
                             images.add(VariantImage.create(variant, imageUrl, false));
                         }
                     }
                 }

                if (newVariantRequest.getAttributes() != null && !newVariantRequest.getAttributes().isEmpty()) {
                    attributeValues.addAll(getAttributeValues(newVariantRequest.getAttributes()));
                }

                product.addVariant(variant);
            }
        }

        productRepository.save(product);
    }

    @Override
    public void updateProductStatus(Long productId, String status) {
        Product product = productRepository.getProductById(productId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_NOT_FOUND));

        if (StringUtils.isBlank(status)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        ProductStatus productStatus;
        try {
            productStatus = ProductStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        switch (productStatus) {
            case ACTIVE -> product.activate();
            case INACTIVE -> product.inactivate();
            case DRAFT -> product.isDraft();
        }

        productRepository.save(product);
    }

    @Override
    @Transactional
    public void updateVariantStockQuantityAndPrice(String uuid, com.phananh.e_commerce.product.presentation.dto.request.management.UpdateVariantStockQuantityAndPriceRequest request) {
        ProductVariant variant = productRepository.getVariantByUuid(uuid)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND));
        variant.updateStockQuantity(request.getStockQuantity());
        variant.updatePrice(request.getPrice());
        
        if (!StringUtils.isBlank(request.getStatus())) {
            try {
                variant.updateStatus(VariantStatus.valueOf(request.getStatus().trim().toUpperCase()));
            } catch (IllegalArgumentException ex) {
                throw new AppException(ErrorCode.INVALID_REQUEST);
            }
        }
        
        productRepository.save(variant);
    }

    @Override
    @Transactional
    public void updateVariantStock(Long variantId, Integer stockQuantity) {
        ProductVariant variant = productRepository.getVariantById(variantId)
                .orElseThrow(() -> new AppException(ErrorCode.PRODUCT_VARIANT_NOT_FOUND));
        variant.updateStockQuantity(stockQuantity);
        productRepository.save(variant);
    }

}


