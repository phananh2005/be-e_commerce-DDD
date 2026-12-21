package com.phananh.e_commerce.review.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.order.application.service.OrderService;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductBriefResponse;
import com.phananh.e_commerce.review.application.dto.response.MyProductReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.MyReviewResponse;
import com.phananh.e_commerce.review.application.dto.response.PendingReviewResponse;
import com.phananh.e_commerce.review.presentation.dto.request.ReviewPageRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import com.phananh.e_commerce.review.application.mapper.ProductReviewMapper;
import com.phananh.e_commerce.review.domain.model.ProductReview;
import com.phananh.e_commerce.review.domain.repository.ProductReviewRepository;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewRequest;
import com.phananh.e_commerce.review.presentation.dto.request.ProductReviewSearchRequest;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ProductReviewService Tests")
class ProductReviewServiceImplTest {

    private static final String PRODUCT_UUID = "7c9e6679-7425-40de-944b-e07fc1f90ae7";
    private static final Long PRODUCT_ID = 10L;
    private static final Long USER_ID = 5L;
    private static final List<Long> VARIANT_IDS = List.of(100L, 101L);

    @Mock ProductReviewRepository productReviewRepository;
    @Mock ProductInternalService productInternalService;
    @Mock OrderService orderService;
    @Mock UserService userService;
    @Mock ProductReviewMapper productReviewMapper;

    @InjectMocks ProductReviewServiceImpl service;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("customer1", null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private ProductReviewRequest request(int rating, String comment) {
        ProductReviewRequest r = new ProductReviewRequest();
        r.setRating(rating);
        r.setComment(comment);
        return r;
    }

    private void stubIdentity() {
        when(productInternalService.getProductIdByUuid(PRODUCT_UUID)).thenReturn(PRODUCT_ID);
        when(userService.getIdByUserName("customer1")).thenReturn(USER_ID);
    }

    private void stubDelivered(boolean delivered) {
        when(productInternalService.getVariantIdsByProductId(PRODUCT_ID)).thenReturn(VARIANT_IDS);
        when(orderService.hasDeliveredOrderContainingVariants(USER_ID, VARIANT_IDS)).thenReturn(delivered);
    }

    @Test
    @DisplayName("Tạo đánh giá khi đã nhận hàng -> lưu và cộng +rating, +1 vào tổng hợp sản phẩm")
    void createReview_delivered_success() {
        stubIdentity();
        stubDelivered(true);
        when(productReviewRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(false);
        when(productReviewRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        service.createReview(PRODUCT_UUID, request(4, "  Tốt  "));

        verify(productReviewRepository).saveAndFlush(argThat(r ->
                r.getRating() == 4 && "Tốt".equals(r.getComment())
                        && r.getUserId().equals(USER_ID) && r.getProductId().equals(PRODUCT_ID)));
        verify(productInternalService).applyRatingChange(PRODUCT_ID, 4, 1);
    }

    @Test
    @DisplayName("Chưa có đơn DELIVERED -> REVIEW_NOT_ALLOWED, không cập nhật rating")
    void createReview_notDelivered_forbidden() {
        stubIdentity();
        stubDelivered(false);
        when(productReviewRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(false);

        AppException ex = assertThrows(AppException.class,
                () -> service.createReview(PRODUCT_UUID, request(5, null)));

        assertEquals(ErrorCode.REVIEW_NOT_ALLOWED, ex.getErrorCode());
        verify(productReviewRepository, never()).saveAndFlush(any());
        verify(productInternalService, never()).applyRatingChange(anyLong(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Đã đánh giá rồi -> REVIEW_ALREADY_EXISTS")
    void createReview_duplicate_conflict() {
        stubIdentity();
        when(productReviewRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(true);

        AppException ex = assertThrows(AppException.class,
                () -> service.createReview(PRODUCT_UUID, request(5, null)));

        assertEquals(ErrorCode.REVIEW_ALREADY_EXISTS, ex.getErrorCode());
        verify(productInternalService, never()).applyRatingChange(anyLong(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Race 2 request song song: unique constraint -> REVIEW_ALREADY_EXISTS")
    void createReview_uniqueViolation_conflict() {
        stubIdentity();
        stubDelivered(true);
        when(productReviewRepository.existsByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(false);
        when(productReviewRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("dup"));

        AppException ex = assertThrows(AppException.class,
                () -> service.createReview(PRODUCT_UUID, request(5, null)));

        assertEquals(ErrorCode.REVIEW_ALREADY_EXISTS, ex.getErrorCode());
        verify(productInternalService, never()).applyRatingChange(anyLong(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Sửa đánh giá 2 -> 5 sao: chỉ cộng delta +3, không đổi review_count")
    void updateReview_appliesDelta() {
        stubIdentity();
        ProductReview existing = ProductReview.create(PRODUCT_ID, USER_ID, 2, "Tệ");
        when(productReviewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.of(existing));
        when(productReviewRepository.saveAndFlush(existing)).thenReturn(existing);

        service.updateReview(PRODUCT_UUID, request(5, "Đổi ý, rất tốt"));

        assertEquals(5, existing.getRating());
        assertEquals("Đổi ý, rất tốt", existing.getComment());
        verify(productInternalService).applyRatingChange(PRODUCT_ID, 3, 0);
    }

    @Test
    @DisplayName("Sửa đồng thời -> CONCURRENT_UPDATE_ERROR, không cập nhật rating")
    void updateReview_optimisticLock_conflict() {
        stubIdentity();
        ProductReview existing = ProductReview.create(PRODUCT_ID, USER_ID, 2, null);
        when(productReviewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.of(existing));
        when(productReviewRepository.saveAndFlush(existing))
                .thenThrow(new ObjectOptimisticLockingFailureException(ProductReview.class, 1L));

        AppException ex = assertThrows(AppException.class,
                () -> service.updateReview(PRODUCT_UUID, request(5, null)));

        assertEquals(ErrorCode.CONCURRENT_UPDATE_ERROR, ex.getErrorCode());
        verify(productInternalService, never()).applyRatingChange(anyLong(), anyLong(), anyInt());
    }

    @Test
    @DisplayName("Sửa khi chưa có đánh giá -> REVIEW_NOT_FOUND")
    void updateReview_notFound() {
        stubIdentity();
        when(productReviewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());

        AppException ex = assertThrows(AppException.class,
                () -> service.updateReview(PRODUCT_UUID, request(5, null)));

        assertEquals(ErrorCode.REVIEW_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    @DisplayName("getMyReview: đã nhận hàng, chưa đánh giá -> canReview = true")
    void getMyReview_canReview() {
        stubIdentity();
        stubDelivered(true);
        when(productReviewRepository.findByUserIdAndProductId(USER_ID, PRODUCT_ID)).thenReturn(Optional.empty());

        MyProductReviewResponse res = service.getMyReview(PRODUCT_UUID);

        assertTrue(res.isHasDeliveredOrder());
        assertTrue(res.isCanReview());
        assertNull(res.getReview());
    }

    @Test
    @DisplayName("Danh sách đánh giá: sortBy không hợp lệ -> INVALID_REQUEST")
    void getReviews_invalidSort() {
        when(productInternalService.getProductIdByUuid(PRODUCT_UUID)).thenReturn(PRODUCT_ID);
        ProductReviewSearchRequest req = new ProductReviewSearchRequest();
        req.setSortBy("userId");

        AppException ex = assertThrows(AppException.class, () -> service.getReviewsByProduct(PRODUCT_UUID, req));
        assertEquals(ErrorCode.INVALID_REQUEST, ex.getErrorCode());
    }

    @Test
    @DisplayName("Domain: rating ngoài 1..5 bị từ chối")
    void domain_rejectsInvalidRating() {
        assertThrows(IllegalArgumentException.class, () -> ProductReview.create(PRODUCT_ID, USER_ID, 0, null));
        assertThrows(IllegalArgumentException.class, () -> ProductReview.create(PRODUCT_ID, USER_ID, 6, null));
        assertThrows(IllegalArgumentException.class, () -> ProductReview.create(PRODUCT_ID, USER_ID, null, null));
    }

    private ReviewPageRequest page(int page, int size) {
        ReviewPageRequest r = new ReviewPageRequest();
        r.setPage(page);
        r.setSize(size);
        return r;
    }

    @Test
    @DisplayName("Chờ đánh giá: bỏ sản phẩm đã đánh giá, gộp trùng theo lần giao gần nhất, phân trang")
    void getPendingReviews_filtersDedupesAndPages() {
        when(userService.getIdByUserName("customer1")).thenReturn(USER_ID);
        UUID newOrder = UUID.randomUUID(), oldOrder = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();
        // newest first, as returned by the order context
        when(orderService.getDeliveredItems(USER_ID)).thenReturn(List.of(
                new DeliveredItemProjection(100L, newOrder, now),                 // product 10 (latest)
                new DeliveredItemProjection(200L, newOrder, now),                 // product 20 (already reviewed)
                new DeliveredItemProjection(101L, oldOrder, now.minusDays(5)),    // product 10 again (older)
                new DeliveredItemProjection(300L, oldOrder, now.minusDays(5)),    // product 30
                new DeliveredItemProjection(999L, oldOrder, now.minusDays(5))));  // unknown variant
        when(productInternalService.getProductBriefsByVariantIds(List.of(100L, 200L, 101L, 300L, 999L))).thenReturn(Map.of(
                100L, new ProductBriefResponse(10L, "p10", "Sản phẩm 10", "a10"),
                101L, new ProductBriefResponse(10L, "p10", "Sản phẩm 10", "a10"),
                200L, new ProductBriefResponse(20L, "p20", "Sản phẩm 20", "a20"),
                300L, new ProductBriefResponse(30L, "p30", "Sản phẩm 30", "a30")));
        when(productReviewRepository.findReviewedProductIds(USER_ID)).thenReturn(List.of(20L));

        Page<PendingReviewResponse> first = service.getPendingReviews(page(0, 1));
        assertEquals(2, first.getTotalElements());
        assertEquals("p10", first.getContent().get(0).getProductUuid());
        assertEquals(newOrder.toString(), first.getContent().get(0).getOrderUuid());

        Page<PendingReviewResponse> second = service.getPendingReviews(page(1, 1));
        assertEquals("p30", second.getContent().get(0).getProductUuid());

        assertTrue(service.getPendingReviews(page(5, 1)).getContent().isEmpty());
    }

    @Test
    @DisplayName("Chờ đánh giá: chưa có đơn đã giao -> trang rỗng")
    void getPendingReviews_noDeliveredOrders() {
        when(userService.getIdByUserName("customer1")).thenReturn(USER_ID);
        when(orderService.getDeliveredItems(USER_ID)).thenReturn(List.of());

        assertEquals(0, service.getPendingReviews(page(0, 10)).getTotalElements());
        verifyNoInteractions(productInternalService);
    }

    @Test
    @DisplayName("Đánh giá của tôi: gắn thông tin sản phẩm vào từng đánh giá")
    void getMyReviews_attachesProduct() {
        when(userService.getIdByUserName("customer1")).thenReturn(USER_ID);
        ProductReview review = ProductReview.create(PRODUCT_ID, USER_ID, 4, "Tốt");
        when(productReviewRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(review), inv.getArgument(1), 1));
        when(productInternalService.getProductBriefsByIds(List.of(PRODUCT_ID)))
                .thenReturn(Map.of(PRODUCT_ID, new ProductBriefResponse(PRODUCT_ID, PRODUCT_UUID, "iPhone", "img")));

        MyReviewResponse item = service.getMyReviews(page(0, 10)).getContent().get(0);

        assertEquals(4, item.getRating());
        assertEquals("Tốt", item.getComment());
        assertEquals(PRODUCT_UUID, item.getProductUuid());
        assertEquals("iPhone", item.getProductName());
    }
}
