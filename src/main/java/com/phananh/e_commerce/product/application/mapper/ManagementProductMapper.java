package com.phananh.e_commerce.product.application.mapper;

import com.phananh.e_commerce.product.application.dto.response.management.ProductDetailResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductSummaryResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductVariantResponseForManagement;
import com.phananh.e_commerce.product.application.dto.response.management.ProductVariantsSummaryResponseForManagement;
import com.phananh.e_commerce.product.domain.model.AttributeValue;
import com.phananh.e_commerce.product.domain.model.Product;
import com.phananh.e_commerce.product.domain.model.ProductVariant;
import com.phananh.e_commerce.product.domain.model.VariantImage;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Mapper(componentModel = "spring")
public interface ManagementProductMapper {

    @Mapping(target = "id", source = "id")
    @Mapping(target = "uuid", source = "uuid")
    @Mapping(target = "name", source = "name")
    @Mapping(target = "avatarUrl", source = "avatarUrl")
    @Mapping(target = "status", expression = "java(product.getStatus() == null ? null : product.getStatus().name())")
    @Mapping(target = "createdBy", source = "createdBy")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "modifiedBy", source = "modifiedBy")
    @Mapping(target = "modifiedAt", source = "modifiedAt")
    ProductSummaryResponseForManagement toManagementProductResponse(Product product);

    @Mapping(target = "id", source = "id")
    @Mapping(target = "uuid", source = "uuid")
    @Mapping(target = "name", source = "name")
    @Mapping(target = "description", source = "description")
    @Mapping(target = "avatarUrl", source = "avatarUrl")
    @Mapping(target = "status", expression = "java(product.getStatus() == null ? null : product.getStatus().name())")
    @Mapping(target = "categoryUuid", ignore = true)
    @Mapping(target = "brandUuid", ignore = true)
    @Mapping(target = "createdBy", source = "createdBy")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "modifiedBy", source = "modifiedBy")
    @Mapping(target = "modifiedAt", source = "modifiedAt")
    ProductDetailResponseForManagement toManagementProductDetailResponse(Product product);

    @Mapping(target = "id", source = "id")
    @Mapping(target = "skuCode", source = "skuCode")
    @Mapping(target = "price", expression = "java(productVariant.getPrice() == null ? null : productVariant.getPrice().doubleValue())")
    @Mapping(target = "stockQuantity", source = "stockQuantity")
    @Mapping(target = "status", expression = "java(productVariant.getStatus() == null ? null : productVariant.getStatus().name())")
    @Mapping(target = "createdAt", source = "createdAt")
    @Mapping(target = "modifiedAt", source = "modifiedAt")
    @Mapping(target = "createdBy", source = "createdBy")
    @Mapping(target = "modifiedBy", source = "modifiedBy")
    @Mapping(target = "variantImageUrl", expression = "java(imagesToManagementImageSet(productVariant.getImages()))")
    @Mapping(target = "attributes", expression = "java(attributesToManagementAttributeSet(productVariant.getAttributeValues()))")
    ProductVariantResponseForManagement toManagementProductVariantResponse(ProductVariant productVariant);

    // Mapper for VariantImage -> management ProductVariantResponse.Image
    @Mapping(source = "id", target = "imageId")
    @Mapping(source = "uuid", target = "imageUuid")
    @Mapping(source = "imageUrl", target = "imageUrl")
    @Mapping(source = "avatar", target = "avatar")
    ProductVariantResponseForManagement.Image toManagementVariantImageResponse(VariantImage image);

    // Convert Set<VariantImage> to Set<ProductVariantResponse.Image>
    default Set<ProductVariantResponseForManagement.Image> imagesToManagementImageSet(Set<VariantImage> images) {
        if (images == null) {
            return Set.of();
        }
        return images.stream()
                .map(this::toManagementVariantImageResponse)
                .collect(Collectors.toSet());
    }

    // Mapper for AttributeValue -> management ProductVariantResponse.Attribute
    @Mapping(source = "attribute.id", target = "attributeId")
    @Mapping(source = "attribute.name", target = "attributeName")
    @Mapping(source = "value", target = "attributeValue")
    ProductVariantResponseForManagement.Attribute toManagementAttributeResponse(AttributeValue attributeValue);

    // Convert Set<AttributeValue> to Set<ProductVariantResponse.Attribute>
    default Set<ProductVariantResponseForManagement.Attribute> attributesToManagementAttributeSet(Set<AttributeValue> attributes) {
        if (attributes == null) {
            return Set.of();
        }
        // Same order on every request
        return attributes.stream()
                .map(this::toManagementAttributeResponse)
                .sorted(Comparator.comparing(ProductVariantResponseForManagement.Attribute::getAttributeId, Comparator.nullsLast(Comparator.naturalOrder())))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    @Mapping(target = "variantId", source = "id")
    @Mapping(target = "variantUuid", source = "uuid")
    @Mapping(target = "skuCode", source = "skuCode")
    @Mapping(target = "stockQuantity", source = "stockQuantity")
    @Mapping(target = "price", expression = "java(productVariant.getPrice() == null ? null : productVariant.getPrice().doubleValue())")
    @Mapping(target = "status", expression = "java(productVariant.getStatus() == null ? null : productVariant.getStatus().name())")
    @Mapping(target = "avatarImageUrl", expression = "java(getAvatarImageUrl(productVariant.getImages()))")
    ProductVariantsSummaryResponseForManagement.Variant toManagementProductVariantSummary(ProductVariant productVariant);

    default String getAvatarImageUrl(Set<VariantImage> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        return images.stream()
                .filter(VariantImage::isAvatar)
                .map(VariantImage::getImageUrl)
                .findFirst()
                .orElse(null);
    }
}



