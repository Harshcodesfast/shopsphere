package com.ecommerce.product.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public record ProductRequest(

    @NotBlank(message = "Product name is required")
    String name,

    @NotBlank(message = "Brand is required")
    String brand,

    String description,

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.01")
    BigDecimal price,

    @NotNull
    @PositiveOrZero
    Integer stockQuantity,

    @NotNull
    Boolean available,

    @NotNull
    @Positive
    Long categoryId

) {}