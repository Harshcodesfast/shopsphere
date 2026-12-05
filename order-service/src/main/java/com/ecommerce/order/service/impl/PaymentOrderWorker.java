
package com.ecommerce.order.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.order.dto.request.OrderRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.entity.CheckoutSessionItem;
import com.ecommerce.order.service.OrderService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentOrderWorker {

    private final OrderService orderService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OrderResponse createPaidOrder(
            OrderRequest request,
            Long userId,
            String accessToken,
            String idempotencyKey,
            List<CheckoutSessionItem> checkoutItems) {

        return orderService.createPaidOrder(
                request,
                userId,
                accessToken,
                idempotencyKey,
                checkoutItems
        );
    }
}
