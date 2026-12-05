package com.ecommerce.order.service;

import com.ecommerce.order.dto.request.CreatePaymentRequest;
import com.ecommerce.order.dto.response.CreatePaymentResponse;

public interface CheckoutService {

    CreatePaymentResponse createCheckout(
            CreatePaymentRequest request,
            Long userId,
            String accessToken
    );
}