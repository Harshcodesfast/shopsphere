package com.ecommerce.order.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.order.client.ProductServiceClient;
import com.ecommerce.order.client.dto.ProductResponse;
import com.ecommerce.order.dto.InventoryExecution;
import com.ecommerce.order.dto.request.OrderItemRequest;
import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.response.OrderItemResponse;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderStatusHistoryResponse;
import com.ecommerce.order.entity.CheckoutSession;
import com.ecommerce.order.entity.CheckoutSessionItem;
import com.ecommerce.order.entity.Order;
import com.ecommerce.order.entity.OrderItem;
import com.ecommerce.order.entity.OrderStatusHistory;
import com.ecommerce.order.enums.OrderStatus;
import com.ecommerce.order.enums.PaymentMethod;
import com.ecommerce.order.enums.PaymentStatus;
import com.ecommerce.order.exception.InvalidOrderStateException;
import com.ecommerce.order.exception.ResourceNotFoundException;
import com.ecommerce.order.repository.CheckoutSessionRepository;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OrderStatusHistoryRepository;
import com.ecommerce.order.service.InventorySagaService;
import com.ecommerce.order.service.OrderService;
import com.ecommerce.order.service.PaymentService;
import com.ecommerce.order.util.OrderFingerprint;
import com.razorpay.RazorpayException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductServiceClient productServiceClient;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final CheckoutSessionRepository checkoutSessionRepository;
    private final PaymentService paymentService;
    private final InventorySagaService inventorySagaService;

    // COD order creation
    @Override
    public OrderResponse createOrder(
            OrderRequest request,
            Long userId,
            String accessToken,
            String idempotencyKey) {

        return createOrderInternal(
                request,
                userId,
                accessToken,
                idempotencyKey,
                PaymentMethod.COD,
                PaymentStatus.PENDING,
                null);
    }

    // Razorpay order creation after successful payment verification
    @Override
    public OrderResponse createPaidOrder(
            OrderRequest request,
            Long userId,
            String accessToken,
            String idempotencyKey,
            List<CheckoutSessionItem> checkoutItems) {

        return createOrderInternal(
                request,
                userId,
                accessToken,
                idempotencyKey,
                PaymentMethod.RAZORPAY,
                PaymentStatus.SUCCESS,
                checkoutItems);
    }

    // Shared order creation logic
    private OrderResponse createOrderInternal(
            OrderRequest request,
            Long userId,
            String accessToken,
            String idempotencyKey,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            List<CheckoutSessionItem> checkoutItems) {

        if (idempotencyKey == null
                || idempotencyKey.isBlank()
                || idempotencyKey.length() > 100) {

            throw new IllegalArgumentException(
                    "A valid Idempotency-Key is required");
        }

        List<OrderItemRequest> consolidatedItems =
                consolidateItems(request.items());

        String requestHash =
                OrderFingerprint.generate(consolidatedItems);

        // Return the existing order for a matching idempotent request.
        var existingOrder =
                orderRepository.findByUserIdAndIdempotencyKey(
                        userId, idempotencyKey);

        if (existingOrder.isPresent()) {

            Order existing = existingOrder.get();

            if (!requestHash.equals(existing.getRequestHash())) {
                throw new InvalidOrderStateException(
                        "Idempotency key was already used for a different order");
            }

            if (existing.getPaymentMethod() != paymentMethod) {
                throw new InvalidOrderStateException(
                        "Idempotency key was already used with a different payment method");
            }

            return mapToResponse(existing);
        }

        // Validate and index checkout snapshots for Razorpay orders.
        Map<Long, CheckoutSessionItem> checkoutSnapshots =
                new LinkedHashMap<>();

        if (paymentMethod == PaymentMethod.RAZORPAY) {

            if (checkoutItems == null || checkoutItems.isEmpty()) {
                throw new InvalidOrderStateException(
                        "Checkout price snapshots are missing");
            }

            for (CheckoutSessionItem item : checkoutItems) {

                if (checkoutSnapshots.put(
                        item.getProductId(), item) != null) {

                    throw new InvalidOrderStateException(
                            "Duplicate product in checkout snapshots");
                }
            }
        }

        Order order = new Order();

        order.setUserId(userId);
        order.setIdempotencyKey(idempotencyKey);
        order.setRequestHash(requestHash);
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentMethod(paymentMethod);
        order.setPaymentStatus(paymentStatus);

        BigDecimal totalAmount = BigDecimal.ZERO;

        List<OrderItem> orderItems = new ArrayList<>();

        // Fetch product details and prepare order-item snapshots first.
        // Actual stock reservation is performed by InventorySagaService.
        for (OrderItemRequest itemRequest : consolidatedItems) {

            ProductResponse product =
                    productServiceClient.getProductById(
                            itemRequest.productId(),
                            accessToken);

            if (product == null
                    || !Boolean.TRUE.equals(product.available())) {

                throw new IllegalStateException(
                        "Product is unavailable: "
                                + itemRequest.productId());
            }

            if (product.stockQuantity() == null
                    || product.stockQuantity() < itemRequest.quantity()) {

                throw new IllegalStateException(
                        "Insufficient stock for product: "
                                + itemRequest.productId());
            }

            BigDecimal unitPrice;
            String productName;

            if (paymentMethod == PaymentMethod.RAZORPAY) {

                CheckoutSessionItem snapshot =
                        checkoutSnapshots.get(itemRequest.productId());

                if (snapshot == null
                        || snapshot.getQuantity() == null
                        || !snapshot.getQuantity().equals(
                                itemRequest.quantity())
                        || snapshot.getUnitPrice() == null
                        || snapshot.getUnitPrice().compareTo(
                                BigDecimal.ZERO) <= 0
                        || snapshot.getSubtotal() == null
                        || snapshot.getSubtotal().compareTo(
                                snapshot.getUnitPrice().multiply(
                                        BigDecimal.valueOf(
                                                snapshot.getQuantity()))) != 0) {

                    throw new InvalidOrderStateException(
                            "Invalid or missing checkout snapshot for product: "
                                    + itemRequest.productId());
                }

                unitPrice = snapshot.getUnitPrice();
                productName = snapshot.getProductName();

            } else {

                if (product.price() == null
                        || product.price().compareTo(
                                BigDecimal.ZERO) <= 0) {

                    throw new IllegalStateException(
                            "Invalid product price: " + product.id());
                }

                unitPrice = product.price();
                productName = product.name();
            }

            BigDecimal subtotal = unitPrice.multiply(
                    BigDecimal.valueOf(itemRequest.quantity()));

            totalAmount = totalAmount.add(subtotal);

            OrderItem orderItem = new OrderItem();

            orderItem.setProductId(product.id());
            orderItem.setProductName(productName);
            orderItem.setUnitPrice(unitPrice);
            orderItem.setQuantity(itemRequest.quantity());
            orderItem.setSubtotal(subtotal);
            orderItem.setOrder(order);

            orderItems.add(orderItem);
        }

        // Ensure transaction synchronization is active before reserving stock.
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {

            throw new IllegalStateException(
                    "Order creation requires an active transaction");
        }

        // Reserve inventory through the durable Saga.
        InventoryExecution execution =
                inventorySagaService.reserveInventory(
                        userId,
                        idempotencyKey,
                        consolidatedItems,
                        accessToken);

        // Complete Saga after order commit.
        // Compensate inventory if the order transaction rolls back.
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        try {
                        	inventorySagaService.markOrderCreated(execution);

                        } catch (RuntimeException exception) {

                            log.error(
                                    "Order committed but Saga completion failed. Attempt ID: {}",
                                    execution.attemptId(),
                                    exception);
                        }
                    }

                    @Override
                    public void afterCompletion(int status) {

                        if (status == STATUS_ROLLED_BACK) {

                            try {
                            	inventorySagaService.compensateInventory(
                            	        execution,
                            	        accessToken);

                            } catch (RuntimeException exception) {

                                log.error(
                                        "Order transaction rolled back and Saga compensation failed. Attempt ID: {}",
                                        execution.attemptId(),
                                        exception);
                            }
                        }
                    }
                });

        // Persist the order after inventory reservation.
        order.setTotalAmount(totalAmount);
        order.setItems(orderItems);

        Order savedOrder =
                orderRepository.saveAndFlush(order);

        recordStatusChange(
                savedOrder,
                null,
                OrderStatus.PLACED,
                userId);

        return mapToResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderStatusHistory(
            Long orderId,
            Long userId) {

        if (!orderRepository.existsByIdAndUserId(orderId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found");
        }

        return statusHistoryRepository
                .findByOrderIdOrderByChangedAtDesc(orderId)
                .stream()
                .map(history -> new OrderStatusHistoryResponse(
                        history.getId(),
                        history.getPreviousStatus(),
                        history.getNewStatus(),
                        history.getChangedBy(),
                        history.getChangedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderStatusHistoryResponse> getOrderStatusHistoryForAdmin(
            Long orderId) {

        if (!orderRepository.existsById(orderId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found");
        }

        return statusHistoryRepository
                .findByOrderIdOrderByChangedAtDesc(orderId)
                .stream()
                .map(history -> new OrderStatusHistoryResponse(
                        history.getId(),
                        history.getPreviousStatus(),
                        history.getNewStatus(),
                        history.getChangedBy(),
                        history.getChangedAt()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByUserId(
            Long userId,
            Pageable pageable) {

        return orderRepository
                .findByUserId(userId, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderById(
            Long orderId,
            Long userId) {

        Order order = orderRepository.findById(orderId)
                .filter(existingOrder ->
                        existingOrder.getUserId().equals(userId))
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        return mapToResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByStatus(
            Long userId,
            OrderStatus status,
            Pageable pageable) {

        return orderRepository
                .findByUserIdAndStatus(userId, status, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional
    public void updateOrderStatus(
            Long orderId,
            OrderStatus newStatus,
            String accessToken,
            Long adminUserId) {

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (!isValidTransition(order.getStatus(), newStatus)) {

            throw new InvalidOrderStateException(
                    "Cannot change order status from "
                            + order.getStatus()
                            + " to "
                            + newStatus);
        }

        // Restore inventory when admin cancels an order.
        if (newStatus == OrderStatus.CANCELLED) {

            for (OrderItem item : order.getItems()) {

                String operationId = inventoryOperationId(
                        "order:" + order.getId(),
                        item.getProductId(),
                        "RELEASE");

                productServiceClient.releaseStock(
                        item.getProductId(),
                        operationId,
                        item.getQuantity(),
                        accessToken);
            }

            refundRazorpayPayment(order);
        }

        OrderStatus previousStatus = order.getStatus();

        order.setStatus(newStatus);
        orderRepository.save(order);

        recordStatusChange(
                order,
                previousStatus,
                newStatus,
                adminUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getOrderByIdempotencyKey(
            OrderRequest request,
            Long userId,
            String idempotencyKey) {

        Order order = orderRepository
                .findByUserIdAndIdempotencyKey(userId, idempotencyKey)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        String requestHash =
                OrderFingerprint.generate(
                        consolidateItems(request.items()));

        if (!requestHash.equals(order.getRequestHash())) {

            throw new InvalidOrderStateException(
                    "Idempotency key was already used for a different order");
        }

        return mapToResponse(order);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrders(Pageable pageable) {

        return orderRepository
                .findAll(pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getAllOrdersByStatus(
            OrderStatus status,
            Pageable pageable) {

        return orderRepository
                .findByStatus(status, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> searchOrders(
            Long userId,
            OrderStatus status,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable) {

        if (startDate != null
                && endDate != null
                && startDate.isAfter(endDate)) {

            throw new IllegalArgumentException(
                    "Start date cannot be after end date");
        }

        return orderRepository
                .searchOrders(
                        userId,
                        status,
                        startDate,
                        endDate,
                        pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> getOrdersByDateRange(
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable) {

        if (startDate == null
                || endDate == null
                || startDate.isAfter(endDate)) {

            throw new IllegalArgumentException(
                    "Invalid date range");
        }

        return orderRepository
                .findByCreatedAtBetween(startDate, endDate, pageable)
                .map(this::mapToResponse);
    }

    @Override
    @Transactional
    public void cancelOrder(
            Long orderId,
            Long userId,
            String accessToken) {

        Order order = orderRepository
                .findByIdAndUserIdForUpdate(orderId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Order not found"));

        if (order.getStatus() != OrderStatus.PLACED) {

            throw new InvalidOrderStateException(
                    "Only placed orders can be cancelled");
        }

        // Restore inventory.
        for (OrderItem item : order.getItems()) {

            String operationId = inventoryOperationId(
                    "order:" + order.getId(),
                    item.getProductId(),
                    "RELEASE");

            productServiceClient.releaseStock(
                    item.getProductId(),
                    operationId,
                    item.getQuantity(),
                    accessToken);
        }

        refundRazorpayPayment(order);

        OrderStatus previousStatus = order.getStatus();

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        recordStatusChange(
                order,
                previousStatus,
                OrderStatus.CANCELLED,
                userId);
    }

    private void refundRazorpayPayment(Order order) {

        // COD orders don't require refunds.
        if (order.getPaymentMethod() != PaymentMethod.RAZORPAY) {
            return;
        }

        // Refund only successfully captured payments.
        if (order.getPaymentStatus() != PaymentStatus.SUCCESS) {
            return;
        }

        CheckoutSession session = checkoutSessionRepository
                .findByOrderId(order.getId())
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Checkout session not found for order: "
                                        + order.getId()));

        // Prevent duplicate refunds.
        if (session.getPaymentStatus() == PaymentStatus.REFUND_PENDING
                || session.getPaymentStatus() == PaymentStatus.REFUNDED) {

            order.setPaymentStatus(session.getPaymentStatus());
            return;
        }

        // Save payment recovery state if the refund outcome is uncertain.
        session.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        order.setPaymentStatus(PaymentStatus.REFUND_PENDING);

        try {

            JSONObject refund = paymentService.refundPayment(
                    session.getRazorpayPaymentId(),
                    session.getOrCreateRefundReceipt());

            if (refund.has("id")) {
                session.setRazorpayRefundId(refund.getString("id"));
            }

            String refundStatus =
                    refund.optString("status", "pending");

            PaymentStatus status =
                    "processed".equalsIgnoreCase(refundStatus)
                            ? PaymentStatus.REFUNDED
                            : PaymentStatus.REFUND_PENDING;

            session.setPaymentStatus(status);
            order.setPaymentStatus(status);

        } catch (RazorpayException | RuntimeException exception) {

            // Outcome may be uncertain. Never automatically retry here.
            session.setPaymentStatus(PaymentStatus.REFUND_PENDING);
            order.setPaymentStatus(PaymentStatus.REFUND_PENDING);
        }

        checkoutSessionRepository.save(session);
    }

    private boolean isValidTransition(
            OrderStatus current,
            OrderStatus next) {

        return switch (current) {

            case PLACED ->
                    next == OrderStatus.CONFIRMED
                            || next == OrderStatus.CANCELLED;

            case CONFIRMED ->
                    next == OrderStatus.PROCESSING
                            || next == OrderStatus.CANCELLED;

            case PROCESSING ->
                    next == OrderStatus.SHIPPED;

            case SHIPPED ->
                    next == OrderStatus.DELIVERED;

            case DELIVERED, CANCELLED -> false;
        };
    }

    private OrderResponse mapToResponse(Order order) {

        List<OrderItemResponse> items = order.getItems()
                .stream()
                .map(item -> new OrderItemResponse(
                        item.getProductId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getSubtotal()))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                items);
    }

    private List<OrderItemRequest> consolidateItems(
            List<OrderItemRequest> items) {

        Map<Long, Integer> quantities = new LinkedHashMap<>();

        for (OrderItemRequest item : items) {
            quantities.merge(
                    item.productId(),
                    item.quantity(),
                    Math::addExact);
        }

        return quantities.entrySet()
                .stream()
                .map(entry -> new OrderItemRequest(
                        entry.getKey(),
                        entry.getValue()))
                .toList();
    }

    private void recordStatusChange(
            Order order,
            OrderStatus previousStatus,
            OrderStatus newStatus,
            Long changedBy) {

        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);

        statusHistoryRepository.save(history);
    }

    private String inventoryOperationId(
            String scopeId,
            Long productId,
            String operation) {

        return scopeId
                + ":product:"
                + productId
                + ":"
                + operation;
    }
}