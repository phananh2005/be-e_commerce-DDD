package com.phananh.e_commerce.order.application.service.impl;

import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.order.application.mapper.OrderMapper;
import com.phananh.e_commerce.order.domain.model.Order;
import com.phananh.e_commerce.order.domain.model.OrderItem;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.domain.repository.CartItemRepository;
import com.phananh.e_commerce.order.domain.repository.OrderItemRepository;
import com.phananh.e_commerce.order.domain.repository.OrderRepository;
import com.phananh.e_commerce.order.presentation.dto.request.order.CheckoutRequest;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductInfoResponse;
import com.phananh.e_commerce.product.application.service.ManagementProductService;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import com.phananh.e_commerce.voucher.application.dto.response.VoucherDiscount;
import com.phananh.e_commerce.voucher.application.service.VoucherService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService: status changes and vouchers")
class OrderServiceImplTest {

    private static final UUID ORDER_UUID = UUID.randomUUID();
    private static final Long VARIANT_ID = 7L;

    @Mock OrderRepository orderRepository;
    @Mock OrderItemRepository orderItemRepository;
    @Mock CartItemRepository cartItemRepository;
    @Mock ProductInternalService productService;
    @Mock ManagementProductService managementProductService;
    @Mock UserService userService;
    @Mock VoucherService voucherService;
    @Mock OrderMapper orderMapper;

    @InjectMocks OrderServiceImpl service;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Order stubOrder(OrderStatus status) {
        Order order = Order.builder().id(1L).status(status).build();
        when(orderRepository.findByUuidForUpdate(ORDER_UUID)).thenReturn(Optional.of(order));
        return order;
    }

    private void stubStock(int stock) {
        ProductInfoResponse product = new ProductInfoResponse();
        product.setStockQuantity(stock);
        product.setVariantPrice(new BigDecimal("100000"));
        when(productService.getProductInfoByVariantId(VARIANT_ID)).thenReturn(product);
    }

    private void stubItem() {
        when(orderItemRepository.findByOrder_Id(1L))
                .thenReturn(List.of(OrderItem.builder().variantId(VARIANT_ID).quantity(2).build()));
        stubStock(5);
    }

    private ErrorCode errorOf(Runnable action) {
        return assertThrows(AppException.class, action::run).getErrorCode();
    }

    @Test
    @DisplayName("cancelling restores stock and gives the voucher back")
    void cancel() {
        Order order = stubOrder(OrderStatus.PENDING);
        stubItem();
        service.updateOrderStatus(ORDER_UUID.toString(), "CANCELLED", "Đổi ý");
        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        verify(managementProductService).updateVariantStock(VARIANT_ID, 7);
        verify(voucherService).release(1L);
    }

    @Test
    @DisplayName("returning restores stock but keeps the voucher used")
    void returned() {
        stubOrder(OrderStatus.DELIVERED);
        stubItem();
        service.updateOrderStatus(ORDER_UUID.toString(), "RETURNED", "Lỗi");
        verify(managementProductService).updateVariantStock(VARIANT_ID, 7);
        verifyNoInteractions(voucherService);
    }

    @Test
    @DisplayName("a cancelled order cannot be reopened or cancelled again")
    void cancelledIsFinal() {
        stubOrder(OrderStatus.CANCELLED);
        for (String next : List.of("CONFIRMED", "CANCELLED")) {
            assertEquals(ErrorCode.INVALID_ORDER_STATUS_TRANSITION,
                    errorOf(() -> service.updateOrderStatus(ORDER_UUID.toString(), next, "x")));
        }
        verifyNoInteractions(managementProductService, voucherService);
        verify(orderRepository, never()).save(any());
    }

    @Test
    @DisplayName("unknown or missing status is an invalid request")
    void badStatus() {
        stubOrder(OrderStatus.PENDING);
        assertEquals(ErrorCode.INVALID_REQUEST, errorOf(() -> service.updateOrderStatus(ORDER_UUID.toString(), "NOPE", null)));
        assertEquals(ErrorCode.INVALID_REQUEST, errorOf(() -> service.updateOrderStatus(ORDER_UUID.toString(), null, null)));
    }

    private CheckoutRequest checkout(String voucherCode) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("customer1", null, List.of()));
        when(userService.getIdByUserName("customer1")).thenReturn(5L);
        when(productService.getVariantIdByUuid("v")).thenReturn(VARIANT_ID);
        stubStock(5);
        when(orderRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        CheckoutRequest.Item item = new CheckoutRequest.Item();
        item.setVariantUuid("v");
        item.setQuantity(2);
        return CheckoutRequest.builder().fullName("A").phoneNumber("0900000000").shippingAddress("HN").paymentMethod("COD")
                .shippingFee(new BigDecimal("30000")).voucherCode(voucherCode).items(List.of(item)).build();
    }

    private Order savedOrder() {
        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("checkout applies the server-computed discount to the items total")
    void checkoutWithVoucher() {
        CheckoutRequest request = checkout("sale10");
        when(voucherService.redeem(eq("sale10"), eq(5L), any(), eq(new BigDecimal("200000"))))
                .thenReturn(new VoucherDiscount("SALE10", new BigDecimal("20000")));
        service.checkout(request);
        Order order = savedOrder();
        assertEquals("SALE10", order.getVoucherCode());
        assertEquals(new BigDecimal("200000"), order.getTotalPrice());
        assertEquals(new BigDecimal("210000"), order.getPayableAmount());
    }

    @Test
    @DisplayName("checkout without a voucher is unchanged")
    void checkoutWithoutVoucher() {
        service.checkout(checkout("  "));
        assertEquals(new BigDecimal("230000"), savedOrder().getPayableAmount());
        verifyNoInteractions(voucherService);
    }
}
