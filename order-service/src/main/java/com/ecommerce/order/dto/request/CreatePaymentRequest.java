package com.ecommerce.order.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record CreatePaymentRequest(

    @NotEmpty(message = "Order items cannot be empty")
    List<@NotNull @Valid OrderItemRequest> items

) {}