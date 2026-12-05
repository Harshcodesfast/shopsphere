package com.ecommerce.order.dto.request;

import jakarta.validation.constraints.NotBlank;

public record VerifyPaymentRequest(

    @NotBlank(message = "Razorpay order ID is required")
    String razorpayOrderId,

    @NotBlank(message = "Razorpay payment ID is required")
    String razorpayPaymentId,

    @NotBlank(message = "Payment signature is required")
    String razorpaySignature

) {}
