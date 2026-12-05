package com.ecommerce.order.dto.response;

public record CreatePaymentResponse(

    String razorpayKeyId,
    String razorpayOrderId,
    Long amount,
    String currency

) {}