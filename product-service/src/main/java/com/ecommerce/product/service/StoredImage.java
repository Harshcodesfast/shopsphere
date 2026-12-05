
package com.ecommerce.product.service;

public record StoredImage(
        byte[] data,
        String contentType
) {}
