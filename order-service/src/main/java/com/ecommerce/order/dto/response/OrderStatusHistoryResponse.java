package com.ecommerce.order.dto.response;

import java.time.LocalDateTime;

import com.ecommerce.order.enums.OrderStatus;

public record OrderStatusHistoryResponse(
        Long id,
        OrderStatus previousStatus,
        OrderStatus newStatus,
        Long changedBy,
        LocalDateTime changedAt
) {}