package com.phananh.e_commerce.order.infrastructure.persistence.repository.springdata;

import com.phananh.e_commerce.order.domain.model.OrderItem;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SpringDataOrderItemRepository extends JpaRepository<OrderItem, Long> {
    List<OrderItem> findByOrder_Id(Long orderId);
    boolean existsByVariantId(Long variantId);
    boolean existsByOrder_UserIdAndOrder_StatusAndVariantIdIn(Long userId, OrderStatus status, Collection<Long> variantIds);

    @Query("""
            select new com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection(
                oi.variantId, o.uuid, coalesce(o.modifiedAt, o.createdAt))
            from OrderItem oi join oi.order o
            where o.userId = :userId and o.status = :status
            order by coalesce(o.modifiedAt, o.createdAt) desc
            """)
    List<DeliveredItemProjection> findItemsByUserIdAndStatus(@Param("userId") Long userId, @Param("status") OrderStatus status);
}


