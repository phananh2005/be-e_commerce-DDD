package com.phananh.e_commerce.order.domain.model;

import com.phananh.e_commerce.core.domain.model.entity.BaseEntity;
import com.phananh.e_commerce.core.util.NumberUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.order.application.dto.command.OrderCreateCommand;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.domain.model.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "orders")
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Order extends BaseEntity{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", columnDefinition = "BINARY(16)", unique = true, nullable = false)
    private UUID uuid;

    @Column(nullable = false)
    private Long userId;

    @Column(name = "total_price", precision = 19, scale = 2, nullable = false)
    private BigDecimal totalPrice;

    @Column(name = "shipping_fee", precision = 19, scale = 2)
    @Builder.Default
    private BigDecimal shippingFee = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "phone_number", length = 15)
    private String phoneNumber;

    @Column(name = "shipping_address", columnDefinition = "TEXT", nullable = false)
    private String shippingAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 50)
    private PaymentMethod paymentMethod;

    @Column(name = "is_paid", nullable = false)
    @Builder.Default
    private Boolean isPaid = false;

    @Column(name = "payment_date")
    private LocalDateTime paymentDate;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY, cascade = CascadeType.PERSIST, orphanRemoval = true)
    @Builder.Default
    private Set<OrderItem> orderItems = new HashSet<>();

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "voucher_code", length = 50)
    private String voucherCode;

    @Column(name = "discount_amount", precision = 19, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal discountAmount = BigDecimal.ZERO;

    public static Order createFirst(OrderCreateCommand command) {
        if(command == null) throw new IllegalArgumentException("Command must not be null");
        if(NumberUtils.isNullOrNegative(command.getUserId())) throw new IllegalArgumentException("User id must be a positive number");
        if(StringUtils.isBlank(command.getFullName())) throw new IllegalArgumentException("Full name must not be null or empty");
        if(StringUtils.isBlank(command.getPhoneNumber())) throw new IllegalArgumentException("Phone number must not be null or empty");
        if(StringUtils.isBlank(command.getShippingAddress())) throw new IllegalArgumentException("Shipping address must not be null or empty");
        if(command.getPaymentMethod() == null) throw new IllegalArgumentException("Payment method must not be null");

        Boolean isPaid = command.getIsPaid() != null ? command.getIsPaid() : false;
        return Order.builder()
                .userId(command.getUserId())
                .fullName(command.getFullName())
                .phoneNumber(command.getPhoneNumber())
                .shippingAddress(command.getShippingAddress())
                .paymentMethod(command.getPaymentMethod())
                .isPaid(isPaid)
                .paymentDate(isPaid ? LocalDateTime.now() : null)
                .totalPrice(BigDecimal.ZERO)
                .build();
    }

    public void updateTotalPrice(BigDecimal totalPrice) {
        if(NumberUtils.isNullOrNegative(totalPrice)) throw new IllegalArgumentException("Total price must be a non-negative number");
        this.totalPrice = totalPrice;
    }

    public void updateShippingFee(BigDecimal shippingFee) {
        if(NumberUtils.isNullOrNegative(shippingFee)) throw new IllegalArgumentException("Shipping fee must be a non-negative number");
        this.shippingFee = shippingFee;
    }

    public void updateStatusWithReason(OrderStatus status, String cancellationReason) {
        if (status == null) throw new IllegalArgumentException("Status must not be null");
        if (!this.status.canTransitionTo(status)) {
            throw new IllegalStateException("Cannot change order status from " + this.status + " to " + status);
        }
        if ((status == OrderStatus.CANCELLED || status == OrderStatus.RETURNED) && StringUtils.isBlank(cancellationReason)) {
            throw new IllegalArgumentException("Cancellation reason must not be null or empty for CANCELLED or RETURNED status");
        }
        this.status = status;
        if (status == OrderStatus.DELIVERED && !isPaid) {
            // COD: the courier collects the money on delivery
            this.isPaid = true;
            this.paymentDate = LocalDateTime.now();
        }
        if (status == OrderStatus.CANCELLED || status == OrderStatus.RETURNED) {
            this.cancellationReason = cancellationReason;
        }
    }

    public void applyVoucher(String voucherCode, BigDecimal discountAmount) {
        if (StringUtils.isBlank(voucherCode)) throw new IllegalArgumentException("Voucher code must not be blank");
        if (NumberUtils.isNullOrNegative(discountAmount) || discountAmount.compareTo(totalPrice) > 0) {
            throw new IllegalArgumentException("Discount must be between 0 and the total price");
        }
        this.voucherCode = voucherCode;
        this.discountAmount = discountAmount;
    }

    /** What the customer pays: items + shipping - discount. {@code totalPrice} is the items only. */
    public BigDecimal getPayableAmount() {
        BigDecimal shipping = shippingFee == null ? BigDecimal.ZERO : shippingFee;
        return totalPrice.add(shipping).subtract(discountAmount);
    }

    public void addOrderItems(Set<OrderItem> items) {
        if(items == null || items.isEmpty()) throw new IllegalArgumentException("Order items must not be null or empty");
        orderItems.clear();
        orderItems.addAll(items);
    }

    @PrePersist
    public void generateUuid() {
        if (this.uuid == null) {
            this.uuid = UUID.randomUUID();
        }
    }
}


