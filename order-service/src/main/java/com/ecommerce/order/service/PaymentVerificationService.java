package com.ecommerce.order.service;

import com.ecommerce.order.dto.request.VerifyPaymentRequest;
import com.ecommerce.order.dto.response.OrderResponse;

public interface PaymentVerificationService {

    OrderResponse verifyPayment(
            VerifyPaymentRequest request,
            Long userId,
            String accessToken
    );
}