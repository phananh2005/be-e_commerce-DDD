package com.phananh.e_commerce.order.domain.model;

import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

import static com.phananh.e_commerce.order.domain.model.enums.OrderStatus.*;
import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Order state machine")
class OrderStatusTransitionTest {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            PENDING, Set.of(CONFIRMED, CANCELLED),
            CONFIRMED, Set.of(SHIPPING, CANCELLED),
            SHIPPING, Set.of(DELIVERED, RETURNED),
            DELIVERED, Set.of(RETURNED),
            CANCELLED, Set.of(),
            RETURNED, Set.of());

    @Test
    @DisplayName("every pair of statuses follows the table, including staying in place")
    void allPairs() {
        for (OrderStatus from : OrderStatus.values()) {
            for (OrderStatus to : OrderStatus.values()) {
                Order order = Order.builder().status(from).build();
                if (ALLOWED.get(from).contains(to)) {
                    order.updateStatusWithReason(to, "reason");
                    assertEquals(to, order.getStatus());
                } else {
                    assertThrows(IllegalStateException.class, () -> order.updateStatusWithReason(to, "reason"), from + " -> " + to);
                    assertEquals(from, order.getStatus());
                }
            }
        }
    }

    @Test
    @DisplayName("a missing cancellation reason leaves the status unchanged")
    void missingReason() {
        Order order = Order.builder().status(PENDING).build();
        assertThrows(IllegalArgumentException.class, () -> order.updateStatusWithReason(CANCELLED, " "));
        assertEquals(PENDING, order.getStatus());
    }

    @Test
    @DisplayName("delivery marks a COD order as paid; a prepaid order keeps its payment date")
    void paidOnDelivery() {
        Order cod = Order.builder().status(SHIPPING).build();
        cod.updateStatusWithReason(DELIVERED, null);
        assertTrue(cod.getIsPaid());
        assertNotNull(cod.getPaymentDate());

        LocalDateTime paidAt = LocalDateTime.of(2026, 12, 1, 8, 0);
        Order prepaid = Order.builder().status(SHIPPING).isPaid(true).paymentDate(paidAt).build();
        prepaid.updateStatusWithReason(DELIVERED, null);
        assertEquals(paidAt, prepaid.getPaymentDate());

        Order returned = Order.builder().status(SHIPPING).build();
        returned.updateStatusWithReason(RETURNED, "Không nhận");
        assertFalse(returned.getIsPaid());
    }

    @Test
    @DisplayName("payable = items + shipping - discount")
    void payable() {
        Order order = Order.builder().totalPrice(new BigDecimal("500000")).shippingFee(new BigDecimal("30000")).build();
        order.applyVoucher("SALE", new BigDecimal("50000"));
        assertEquals(new BigDecimal("480000"), order.getPayableAmount());
        assertThrows(IllegalArgumentException.class, () -> order.applyVoucher("SALE", new BigDecimal("500001")));
    }
}
