package com.ecommerce.product.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class InternalServiceKeyValidator {

    @Value("${services.internal.api-key}")
    private String configuredKey;

    public boolean isValid(String providedKey) {

        if (providedKey == null) {
            return false;
        }

        return MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        );
    }
}