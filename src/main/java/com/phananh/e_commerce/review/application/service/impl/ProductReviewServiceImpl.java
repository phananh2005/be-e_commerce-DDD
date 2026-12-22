package com.phananh.e_commerce.review.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.core.util.SecurityUtils;
import com.phananh.e_commerce.order.application.service.OrderService;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse;
import com.phananh.e_commerce.review.application.dto.response.MyProductReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.MyReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.PendingReviewResponse;
import com.phananh.e_commerce.review.presentation.dto.request.ReviewPageRequest;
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
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
                .map(review -> productReviewMapper.toResponse(review,
                        userService.getUsernameByUserId(review.getUserId()), userService.getAvatarUrlByUserId(review.getUserId())));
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
                .review(review.map(r -> productReviewMapper.toResponse(r, username, userService.getAvatarUrlByUserId(userId))).orElse(null))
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
        return productReviewMapper.toResponse(review, username, userService.getAvatarUrlByUserId(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MyReviewResponse> getMyReviews(ReviewPageRequest request) {
        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        Pageable pageable = PageRequest.of(
                PageUtils.getPageNumber(request.getPage()),
                PageUtils.getPageSize(request.getSize()),
                Sort.by(Sort.Direction.DESC, "modifiedAt").and(Sort.by(Sort.Direction.DESC, "id")));

        Page<ProductReview> reviews = productReviewRepository.findByUserId(userId, pageable);
        Map<Long, ProductBriefResponse> products = productInternalService.getProductBriefsByIds(
                reviews.stream().map(ProductReview::getProductId).toList());

        return reviews.map(review -> {
            ProductBriefResponse product = products.get(review.getProductId());
            return MyReviewResponse.builder()
                    .reviewUuid(review.getUuid() != null ? review.getUuid().toString() : null)
                    .rating(review.getRating())
                    .comment(review.getComment())
                    .createdAt(review.getCreatedAt())
                    .modifiedAt(review.getModifiedAt())
                    .productUuid(product != null ? product.productUuid() : null)
                    .productName(product != null ? product.productName() : null)
                    .avatarUrl(product != null ? product.avatarUrl() : null)
                    .build();
        });
    }

    /**
     * Products the customer received but has not reviewed, most recently delivered first.
     * The list is per customer (bounded by what they bought), so it is built in memory and paged here.
     */
    @Override
    @Transactional(readOnly = true)
    public Page<PendingReviewResponse> getPendingReviews(ReviewPageRequest request) {
        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        Pageable pageable = PageRequest.of(
                PageUtils.getPageNumber(request.getPage()),
                PageUtils.getPageSize(request.getSize()));

        List<DeliveredItemProjection> delivered = orderService.getDeliveredItems(userId);
        if (delivered.isEmpty()) {
            return Page.empty(pageable);
        }
        Map<Long, ProductBriefResponse> productsByVariant = productInternalService.getProductBriefsByVariantIds(
                delivered.stream().map(DeliveredItemProjection::variantId).distinct().toList());
        Set<Long> reviewed = new HashSet<>(productReviewRepository.findReviewedProductIds(userId));

        // delivered is sorted newest first, so the first occurrence of a product is its latest delivery
        Map<Long, PendingReviewResponse> pending = new LinkedHashMap<>();
        for (DeliveredItemProjection item : delivered) {
            ProductBriefResponse product = productsByVariant.get(item.variantId());
            if (product == null || reviewed.contains(product.productId()) || pending.containsKey(product.productId())) {
                continue;
            }
            pending.put(product.productId(), PendingReviewResponse.builder()
                    .productUuid(product.productUuid())
                    .productName(product.productName())
                    .avatarUrl(product.avatarUrl())
                    .orderUuid(item.orderUuid() != null ? item.orderUuid().toString() : null)
                    .deliveredAt(item.deliveredAt())
                    .build());
        }

        List<PendingReviewResponse> all = new ArrayList<>(pending.values());
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return new PageImpl<>(all.subList(from, to), pageable, all.size());
    }

    private boolean hasDeliveredOrder(Long userId, Long productId) {
        List<Long> variantIds = productInternalService.getVariantIdsByProductId(productId);
        return orderService.hasDeliveredOrderContainingVariants(userId, variantIds);
    }
}
