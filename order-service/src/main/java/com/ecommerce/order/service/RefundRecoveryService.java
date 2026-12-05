package com.ecommerce.order.service;

public interface RefundRecoveryService {

    void recoverRefund(Long checkoutSessionId);
}