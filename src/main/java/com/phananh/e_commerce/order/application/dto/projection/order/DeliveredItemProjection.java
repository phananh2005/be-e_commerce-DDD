package com.phananh.e_commerce.order.application.dto.projection.order;

import java.time.LocalDateTime;
import java.util.UUID;

/** One order line of a DELIVERED order: which variant, in which order, delivered when. */
public record DeliveredItemProjection(Long variantId, UUID orderUuid, LocalDateTime deliveredAt) {
}
