package com.phananh.e_commerce.review.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.SecurityUtils;
import com.phananh.e_commerce.order.application.service.OrderService;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.review.application.dto.response.MyProductReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.ProductReviewResponse;
import com.phananh.e_commerce.review.application.mapper.ProductReviewMapper;
import com.phananh.e_commerce.review.application.service.ProductReviewService;
import com.phananh.e_commerce.review.domain.model.ProductReview;
import com.phananh.e_commerce.review.domain.repository.ProductReviewRepository;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewRequest;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewSearchRequest;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProductReviewServiceImpl implements ProductReviewService {

    static Set<String> SORTABLE_FIELDS = Set.of("createdAt", "rating");

    ProductReviewRepository productReviewRepository;
    ProductInternalService productInternalService;
    OrderService orderService;
    UserService userService;
    ProductReviewMapper productReviewMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<ProductReviewResponse> getReviewsByProduct(String productUuid, ProductReviewSearchRequest request) {
        Long productId = productInternalService.getProductIdByUuid(productUuid);

        String sortBy = PageUtils.getSortBy(request.getSortBy());
        if (!SORTABLE_FIELDS.contains(sortBy)) throw new AppException(ErrorCode.INVALID_REQUEST);
        Sort.Direction direction = Sort.Direction.fromOptionalString(PageUtils.getSortType(request.getSortType()))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REQUEST));

        Sort sort = Sort.by(direction, sortBy);
        if (!"createdAt".equals(sortBy)) sort = sort.and(Sort.by(Sort.Direction.DESC, "createdAt"));

        Pageable pageable = PageRequest.of(
                PageUtils.getPageNumber(request.getPage()),
                PageUtils.getPageSize(request.getSize()),
                sort);

        return productReviewRepository.findByProductId(productId, request.getRating(), pageable)
                .map(review -> productReviewMapper.toResponse(review, userService.getUsernameByUserId(review.getUserId())));
    }

    @Override
    @Transactional(readOnly = true)
    public MyProductReviewResponse getMyReview(String productUuid) {
        Long productId = productInternalService.getProductIdByUuid(productUuid);
        String username = SecurityUtils.getCurrentUserName();
        Long userId = userService.getIdByUserName(username);

        Optional<ProductReview> review = productReviewRepository.findByUserIdAndProductId(userId, productId);
        boolean hasDeliveredOrder = hasDeliveredOrder(userId, productId);

        return MyProductReviewResponse.builder()
                .hasDeliveredOrder(hasDeliveredOrder)
                .canReview(hasDeliveredOrder && review.isEmpty())
                .review(review.map(r -> productReviewMapper.toResponse(r, username)).orElse(null))
                .build();
    }

    @Override
    @Transactional
    public void createReview(String productUuid, ProductReviewRequest request) {
        Long productId = productInternalService.getProductIdByUuid(productUuid);
        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());

        if (productReviewRepository.existsByUserIdAndProductId(userId, productId)) {
            throw new AppException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }
        if (!hasDeliveredOrder(userId, productId)) {
            throw new AppException(ErrorCode.REVIEW_NOT_ALLOWED);
        }

        ProductReview review = ProductReview.create(productId, userId, request.getRating(), request.getComment());
        try {
            review = productReviewRepository.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            // 2 request song song vượt qua bước kiểm tra exists -> unique (user_id, product_id) chặn lại
            throw new AppException(ErrorCode.REVIEW_ALREADY_EXISTS);
        }

        productInternalService.applyRatingChange(productId, review.getRating(), 1);
    }

    @Override
    @Transactional
    public ProductReviewResponse updateReview(String productUuid, ProductReviewRequest request) {
        Long productId = productInternalService.getProductIdByUuid(productUuid);
        String username = SecurityUtils.getCurrentUserName();
        Long userId = userService.getIdByUserName(username);

        ProductReview review = productReviewRepository.findByUserIdAndProductId(userId, productId)
                .orElseThrow(() -> new AppException(ErrorCode.REVIEW_NOT_FOUND));

        int oldRating = review.getRating();
        review.update(request.getRating(), request.getComment());
        try {
            review = productReviewRepository.saveAndFlush(review);
        } catch (ObjectOptimisticLockingFailureException e) {
            // Chặn 2 lần sửa đồng thời làm lệch rating_sum
            throw new AppException(ErrorCode.CONCURRENT_UPDATE_ERROR);
        }

        productInternalService.applyRatingChange(productId, review.getRating() - oldRating, 0);
        return productReviewMapper.toResponse(review, username);
    }

    private boolean hasDeliveredOrder(Long userId, Long productId) {
        List<Long> variantIds = productInternalService.getVariantIdsByProductId(productId);
        return orderService.hasDeliveredOrderContainingVariants(userId, variantIds);
    }
}
