package com.ecommerce.product.dto;

import java.math.BigDecimal;

public record ProductResponse(

    Long id,
    String name,
    String brand,
    String description,
    BigDecimal price,
    Integer stockQuantity,
    Boolean available,
    String imageKey,
    Long categoryId,
    String categoryName

) {}