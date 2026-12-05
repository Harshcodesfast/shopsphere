package com.ecommerce.order.client.dto;

import java.math.BigDecimal;

public record ProductResponse(
    Long id,
    String name,
    String brand,
    BigDecimal price,
    Integer stockQuantity,
    Boolean available
) {}