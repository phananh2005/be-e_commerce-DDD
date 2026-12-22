package com.phananh.e_commerce.order.application.service.impl;

import com.phananh.e_commerce.core.util.ListUtils;
import com.phananh.e_commerce.core.util.StringUtils;
import com.phananh.e_commerce.order.application.dto.command.OrderItemCreateCommand;
import com.phananh.e_commerce.order.domain.model.CartItem;
import com.phananh.e_commerce.order.domain.model.Order;
import com.phananh.e_commerce.order.domain.model.OrderItem;
import com.phananh.e_commerce.order.domain.model.enums.OrderStatus;
import com.phananh.e_commerce.order.presentation.dto.request.order.OrderFilterRequest;
import com.phananh.e_commerce.order.domain.model.enums.PaymentMethod;
import com.phananh.e_commerce.order.application.service.OrderService;
import com.phananh.e_commerce.order.application.dto.command.OrderCreateCommand;
import com.phananh.e_commerce.order.application.dto.query.OrderSearchQuery;
import com.phananh.e_commerce.order.application.dto.projection.order.OrderRevenuePeriodProjection;
import com.phananh.e_commerce.order.application.dto.projection.order.OrderRevenueSummaryProjection;
import com.phananh.e_commerce.order.application.dto.projection.order.OrderStatisticsOverviewProjection;
import com.phananh.e_commerce.order.application.dto.projection.order.OrderStatisticsRangeProjection;
import com.phananh.e_commerce.order.presentation.dto.request.order.CheckoutRequest;
import com.phananh.e_commerce.order.presentation.dto.request.order.OrderPreviewRequest;
import com.phananh.e_commerce.order.application.dto.response.order.OrderDetailResponse;
import com.phananh.e_commerce.order.application.dto.response.order.OrderPreviewDetailResponse;
import com.phananh.e_commerce.order.application.dto.response.order.OrderSummaryResponse;
import com.phananh.e_commerce.order.application.dto.response.order.ManagementOrderResponse;
import com.phananh.e_commerce.order.domain.repository.OrderRepository;
import com.phananh.e_commerce.order.domain.repository.OrderItemRepository;
import com.phananh.e_commerce.order.domain.repository.CartItemRepository;
import com.phananh.e_commerce.product.application.service.ProductInternalService;
import com.phananh.e_commerce.product.application.service.ManagementProductService;
import com.phananh.e_commerce.product.application.dto.response.internal.ProductInfoResponse;
import com.phananh.e_commerce.usermanagement.application.service.UserService;
import com.phananh.e_commerce.voucher.application.dto.response.VoucherDiscount;
import com.phananh.e_commerce.voucher.application.service.VoucherService;
import com.phananh.e_commerce.core.exception.AppException;
import com.phananh.e_commerce.core.exception.ErrorCode;
import com.phananh.e_commerce.core.util.SecurityUtils;
import com.phananh.e_commerce.core.util.PageUtils;
import com.phananh.e_commerce.order.application.mapper.OrderMapper;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class OrderServiceImpl implements OrderService {

    OrderRepository orderRepository;
    OrderItemRepository orderItemRepository;
    CartItemRepository cartItemRepository;

    ProductInternalService productService;
    ManagementProductService managementProductService;
    UserService userService;
    VoucherService voucherService;
    OrderMapper orderMapper;

    @Override
    @Transactional(readOnly = true)
    public OrderStatisticsOverviewProjection getStatisticsOverview() {
        return orderRepository.getStatisticsOverview();
    }

    @Override
    @Transactional(readOnly = true)
    public OrderStatisticsRangeProjection getStatisticsByDateRange(LocalDateTime fromDate, LocalDateTime toDate) {
        return orderRepository.getStatisticsByDateRange(fromDate, toDate);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderRevenueSummaryProjection getRevenueSummary(LocalDateTime fromDate, LocalDateTime toDate) {
        return orderRepository.getRevenueSummary(fromDate, toDate);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderRevenuePeriodProjection> getRevenueReport(LocalDateTime fromDate, LocalDateTime toDate, String groupBy) {
        return orderRepository.getRevenueReport(fromDate, toDate, groupBy);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ManagementOrderResponse> getAllOrders(OrderFilterRequest orderFilterRequest) {
        int page = PageUtils.getPageNumber(orderFilterRequest.getPage());
        int size = PageUtils.getPageSize(orderFilterRequest.getSize());
        String sortBy = PageUtils.getSortBy(orderFilterRequest.getSortBy());
        String sortType = PageUtils.getSortType(orderFilterRequest.getSortType());
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.fromString(sortType), sortBy));

        Long userId = null;
        if (!StringUtils.isBlank(orderFilterRequest.getUserUuid())) {
            userId = userService.getIdByUserUuid(orderFilterRequest.getUserUuid());
            if (userId == null) {
                return Page.empty(pageable);
            }
        }

        OrderSearchQuery orderSearchQuery = OrderSearchQuery.builder()
                .orderUuid(orderFilterRequest.getOrderUuid())
                .createdFromDate(orderFilterRequest.getCreatedFromDate())
                .createdToDate(orderFilterRequest.getCreatedToDate())
                .status(orderFilterRequest.getStatus())
                .userId(userId)
                .pageable(pageable)
                .build();

        Page<Order> orderPage = orderRepository.getListOrdersBySearch(orderSearchQuery);

        return orderPage.map(order -> {
            List<OrderItem> orderItems = orderItemRepository.findByOrder_Id(order.getId());
            List<ManagementOrderResponse.Item> items = orderItems.stream()
                    .map(oi -> orderMapper.toManagementOrderItem(oi, productService.getProductInfoByVariantId(oi.getVariantId())))
                    .collect(Collectors.toList());

            String username = null;
            String userUuid = null;
            if (order.getUserId() != null) {
                username = userService.getUsernameByUserId(order.getUserId());
                userUuid = userService.getUuidByUserId(order.getUserId());
            }

            ManagementOrderResponse response = orderMapper.toManagementOrderResponse(order, username);
            response.setUserUuid(userUuid);
            response.setItems(items);
            return response;
        });
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPreviewDetailResponse previewOrder(List<OrderPreviewRequest> orderPreviewRequest, String voucherCode) {
        if (ListUtils.isNullOrEmpty(orderPreviewRequest)) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        var userInfo = userService.getMyInfo();

        List<OrderPreviewDetailResponse.Item> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (OrderPreviewRequest req : orderPreviewRequest) {
            Long variantId = productService.getVariantIdByUuid(req.getVariantUuid());
            ProductInfoResponse productInfo = productService.getProductInfoByVariantId(variantId);
            if (req.getQuantity() == null || req.getQuantity() <= 0) throw new AppException(ErrorCode.INVALID_REQUEST);
            if (req.getQuantity() > productInfo.getStockQuantity())
                throw new AppException(ErrorCode.INSUFFICIENT_STOCK);

            BigDecimal line = productInfo.getVariantPrice().multiply(BigDecimal.valueOf(req.getQuantity()));
            total = total.add(line);

            items.add(orderMapper.toOrderPreviewItem(productInfo, req.getQuantity()));
        }

        OrderPreviewDetailResponse response = orderMapper.toOrderPreviewDetailResponse(userInfo);
        response.setShippingFee(BigDecimal.ZERO);
        response.setTotalPrice(total);
        response.setDiscountAmount(BigDecimal.ZERO);
        if (!StringUtils.isBlank(voucherCode)) {
            Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
            VoucherDiscount voucher = voucherService.quote(voucherCode, userId, total);
            response.setVoucherCode(voucher.code());
            response.setDiscountAmount(voucher.discountAmount());
        }
        response.setPayableAmount(total.add(response.getShippingFee()).subtract(response.getDiscountAmount()));
        response.setItems(items);
        response.setPaymentMethods(Arrays.asList(PaymentMethod.values()));

        return response;
    }

    @Override
    @Transactional
    public void checkout(CheckoutRequest checkoutRequest) {
        if (checkoutRequest == null || checkoutRequest.getItems() == null || checkoutRequest.getItems().isEmpty()) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        PaymentMethod paymentMethod;
        try {
            paymentMethod = PaymentMethod.valueOf(checkoutRequest.getPaymentMethod().trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        Boolean isPaid = paymentMethod != PaymentMethod.COD;
        OrderCreateCommand orderCreateCommand = OrderCreateCommand.builder()
                .userId(userId)
                .fullName(checkoutRequest.getFullName())
                .phoneNumber(checkoutRequest.getPhoneNumber())
                .shippingAddress(checkoutRequest.getShippingAddress())
                .paymentMethod(paymentMethod)
                .isPaid(isPaid)
                .build();

        Order order = Order.createFirst(orderCreateCommand);

        BigDecimal total = BigDecimal.ZERO;
        Set<OrderItem> itemsToSave = new HashSet<>();
        List<CartItem> cartItemsToRemove = new ArrayList<>();

        for (CheckoutRequest.Item item : checkoutRequest.getItems()) {
            Long variantId = productService.getVariantIdByUuid(item.getVariantUuid());
            ProductInfoResponse productInfo = productService.getProductInfoByVariantId(variantId);
            if (item.getQuantity() == null || item.getQuantity() <= 0)
                throw new AppException(ErrorCode.INVALID_REQUEST);
            Integer currentStock = productInfo.getStockQuantity();
            if (item.getQuantity() > currentStock) throw new AppException(ErrorCode.INSUFFICIENT_STOCK);

            BigDecimal price = productInfo.getVariantPrice();
            BigDecimal line = price.multiply(BigDecimal.valueOf(item.getQuantity()));
            total = total.add(line);

            OrderItemCreateCommand orderItemCreateCommand = OrderItemCreateCommand.builder()
                    .order(order)
                    .variantId(variantId)
                    .quantity(item.getQuantity())
                    .price(price)
                    .build();
            OrderItem orderItem = OrderItem.create(orderItemCreateCommand);

            int newStock = currentStock - item.getQuantity();
            managementProductService.updateVariantStock(variantId, Math.max(newStock, 0));
            itemsToSave.add(orderItem);

            cartItemRepository.getByUserIdAndVariantId(userId, variantId)
                    .ifPresent(cartItemsToRemove::add);
        }
        order.updateTotalPrice(total);
        order.updateShippingFee(checkoutRequest.getShippingFee());
        order.addOrderItems(itemsToSave);
        orderRepository.save(order);

        if (!StringUtils.isBlank(checkoutRequest.getVoucherCode())) {
            // Needs the order id, so it runs after the insert. A rejected voucher rolls the whole checkout back.
            VoucherDiscount voucher = voucherService.redeem(checkoutRequest.getVoucherCode(), userId, order.getId(), total);
            order.applyVoucher(voucher.code(), voucher.discountAmount());
        }

        if (!cartItemsToRemove.isEmpty()) {
            cartItemRepository.deleteAll(cartItemsToRemove);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderSummaryResponse> getMyOrder() {
        Long userId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        List<Order> orders = orderRepository.findByUserId(userId);

        return orders.stream().map(order -> {
            List<OrderItem> orderItems = orderItemRepository.findByOrder_Id(order.getId());
            List<OrderSummaryResponse.Item> items = orderItems.stream()
                    .map(oi -> orderMapper.toOrderSummaryItem(
                            oi,
                            productService.getProductInfoByVariantId(oi.getVariantId())
                    ))
                    .collect(Collectors.toList());

            OrderSummaryResponse response = orderMapper.toOrderSummaryResponse(order);
            response.setItems(items);
            return response;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailResponse getOrderDetail(String orderUuid) {
        Order order = orderRepository.findByUuid(UUID.fromString(orderUuid))
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        Long currentUserId = userService.getIdByUserName(SecurityUtils.getCurrentUserName());
        if (!order.getUserId().equals(currentUserId)) {
            throw new AppException(ErrorCode.FORBIDDEN);
        }

        List<OrderItem> orderItems = orderItemRepository.findByOrder_Id(order.getId());

        List<OrderDetailResponse.Item> items = orderItems.stream().map(oi -> {
            ProductInfoResponse p = productService.getProductInfoByVariantId(oi.getVariantId());
            return orderMapper.toCustomerOrderDetailItem(oi, p);
        }).collect(Collectors.toList());

        OrderDetailResponse response = orderMapper.toCustomerOrderDetailResponse(order);
        response.setItems(items);
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDetailResponse getOrderDetailForManagement(String orderUuid) {
        Order order = orderRepository.findByUuid(UUID.fromString(orderUuid))
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        List<OrderItem> orderItems = orderItemRepository.findByOrder_Id(order.getId());

        List<OrderDetailResponse.Item> items = orderItems.stream().map(oi -> {
            ProductInfoResponse p = productService.getProductInfoByVariantId(oi.getVariantId());
            return orderMapper.toCustomerOrderDetailItem(oi, p);
        }).collect(Collectors.toList());

        String username = null;
        String userUuid = null;
        if (order.getUserId() != null) {
            username = userService.getUsernameByUserId(order.getUserId());
            userUuid = userService.getUuidByUserId(order.getUserId());
        }

        OrderDetailResponse response = orderMapper.toCustomerOrderDetailResponse(order);
        response.setUsername(username);
        response.setUserUuid(userUuid);
        response.setItems(items);
        return response;
    }

    @Override
    @Transactional
    public void updateOrderStatus(String orderUuid, String status, String cancellationReason) {
        Order order = orderRepository.findByUuidForUpdate(UUID.fromString(orderUuid))
                .orElseThrow(() -> new AppException(ErrorCode.ORDER_NOT_FOUND));

        OrderStatus newStatus;
        try {
            newStatus = OrderStatus.valueOf(status);
            order.updateStatusWithReason(newStatus, cancellationReason);
        } catch (IllegalStateException e) {
            throw new AppException(ErrorCode.INVALID_ORDER_STATUS_TRANSITION);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AppException(ErrorCode.INVALID_REQUEST);
        }

        // CANCELLED and RETURNED are final, so stock and the voucher are given back at most once.
        boolean isCancelledOrReturned = (newStatus == OrderStatus.CANCELLED || newStatus == OrderStatus.RETURNED);

        if (isCancelledOrReturned) {
            List<OrderItem> orderItems = orderItemRepository.findByOrder_Id(order.getId());
            for (OrderItem item : orderItems) {
                ProductInfoResponse productInfo = productService.getProductInfoByVariantId(item.getVariantId());
                int newStock = productInfo.getStockQuantity() + item.getQuantity();
                managementProductService.updateVariantStock(item.getVariantId(), newStock);
            }
        }
        if (newStatus == OrderStatus.CANCELLED) {
            voucherService.release(order.getId());
        }

        orderRepository.save(order);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasDeliveredOrderContainingVariants(Long userId, Collection<Long> variantIds) {
        if (userId == null || variantIds == null || variantIds.isEmpty()) return false;
        return orderItemRepository.existsByUserIdAndStatusAndVariantIdIn(userId, OrderStatus.DELIVERED, variantIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.phananh.e_commerce.order.application.dto.projection.order.DeliveredItemProjection> getDeliveredItems(Long userId) {
        if (userId == null) return List.of();
        return orderItemRepository.findItemsByUserIdAndStatus(userId, OrderStatus.DELIVERED);
    }
}
