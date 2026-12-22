package com.phananh.e_commerce.review.application.mapper;

import com.phananh.e_commerce.review.application.dto.response.ProductReviewResponse;
import com.phananh.e_commerce.review.domain.model.ProductReview;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ProductReviewMapper {

    @Mapping(target = "reviewUuid", source = "review.uuid")
    @Mapping(target = "rating", source = "review.rating")
    @Mapping(target = "comment", source = "review.comment")
    @Mapping(target = "createdAt", source = "review.createdAt")
    @Mapping(target = "modifiedAt", source = "review.modifiedAt")
    @Mapping(target = "reviewerName", source = "reviewerName")
    @Mapping(target = "reviewerAvatarUrl", source = "reviewerAvatarUrl")
    ProductReviewResponse toResponse(ProductReview review, String reviewerName, String reviewerAvatarUrl);
}
