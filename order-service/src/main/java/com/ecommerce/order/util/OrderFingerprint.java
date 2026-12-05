
package com.ecommerce.order.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.List;

import com.ecommerce.order.dto.request.OrderItemRequest;

public final class OrderFingerprint {

    private OrderFingerprint() {}

    public static String generate(List<OrderItemRequest> items) {

        String canonical = items.stream()
                .sorted(Comparator.comparing(OrderItemRequest::productId))
                .map(item -> item.productId() + ":" + item.quantity())
                .collect(java.util.stream.Collectors.joining("|"));

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    canonical.getBytes(StandardCharsets.UTF_8)
            );

            return java.util.HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable", exception
            );
        }
    }
}
