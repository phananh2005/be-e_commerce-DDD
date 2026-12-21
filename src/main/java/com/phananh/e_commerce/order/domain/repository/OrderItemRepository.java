package com.phananh.e_commerce.order.domain.repository;

import com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection;
import com.phananh.e_commerce.order.domain.model.OrderItem;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderItemRepository {
    OrderItem save(OrderItem orderItem);
    List<OrderItem> findByOrder_Id(Long orderId);
    boolean existsByVariantId(Long variantId);
    boolean existsByUserIdAndStatusAndVariantIdIn(Long userId, OrderStatus status, Collection<Long> variantIds);
    List<DeliveredItemProjection> findItemsByUserIdAndStatus(Long userId, OrderStatus status);
}


