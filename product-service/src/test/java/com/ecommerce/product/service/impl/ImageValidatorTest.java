
package com.ecommerce.product.service.impl;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ImageValidatorTest {

    private ImageValidator validator;

    // Valid 1x1 transparent PNG image.
    private static final byte[] VALID_PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jXioAAAAASUVORK5CYII="
    );

    @BeforeEach
    void setUp() {
        validator = new ImageValidator();
    }

    @Test
    void validPng_shouldPassValidation() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.png", "image/png", VALID_PNG
        );

        assertDoesNotThrow(() -> validator.validate(file));
    }

    @Test
    void nullFile_shouldThrowException() {
        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(null)
        );
    }

    @Test
    void emptyFile_shouldThrowException() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "empty.png", "image/png", new byte[0]
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(file)
        );
    }

    @Test
    void oversizedFile_shouldThrowException() {
        MockMultipartFile file = new MockMultipartFile(
            "image",
            "large.png",
            "image/png",
            new byte[5 * 1024 * 1024 + 1]
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(file)
        );
    }

    @Test
    void unsupportedDeclaredType_shouldThrowException() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.gif", "image/gif", VALID_PNG
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(file)
        );
    }

    @Test
    void mismatchedDeclaredAndDetectedTypes_shouldThrowException() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.jpg", "image/jpeg", VALID_PNG
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(file)
        );
    }

    @Test
    void invalidImageContent_shouldThrowException() {
        byte[] textContent = "This is not an image".getBytes();

        MockMultipartFile file = new MockMultipartFile(
            "image", "fake.png", "image/png", textContent
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> validator.validate(file)
        );
    }
}

