
package com.ecommerce.product.service.impl;

import java.io.IOException;
import java.util.Set;

import org.apache.tika.Tika;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ImageValidator {

    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg",
            "image/png",
            "image/webp"
    );

    private final Tika tika = new Tika();

    public void validate(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Image file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Image size must not exceed 5 MB");
        }

        String declaredType = file.getContentType();

        if (!ALLOWED_TYPES.contains(declaredType)) {
            throw new IllegalArgumentException(
                    "Only JPEG, PNG and WebP images are allowed");
        }

        try {
            String detectedType = tika.detect(file.getBytes());

            if (!ALLOWED_TYPES.contains(detectedType)) {
                throw new IllegalArgumentException(
                        "Invalid image content. Only JPEG, PNG and WebP are allowed");
            }

            if (!detectedType.equals(declaredType)) {
                throw new IllegalArgumentException(
                        "Image content does not match its declared content type");
            }

        } catch (IOException e) {
            throw new IllegalArgumentException(
                    "Unable to verify image file", e);
        }
    }
}
