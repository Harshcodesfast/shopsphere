
package com.ecommerce.product.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.web.MockMultipartFile;

import com.ecommerce.product.exception.ImageStorageException;
import com.ecommerce.product.service.StoredImage;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

@ExtendWith(MockitoExtension.class)
class S3ImageStorageServiceTest {

    @Mock
    private S3Client s3Client;

    @InjectMocks
    private S3ImageStorageService storageService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(
            storageService, "bucket", "test-bucket"
        );
    }

    @Test
    void uploadImage_shouldUploadAndReturnImageKey() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.png", "image/png",
            new byte[] {1, 2, 3}
        );

        String imageKey = storageService.uploadImage(file);

        assertNotNull(imageKey);
        assertTrue(imageKey.endsWith(".png"));

        verify(s3Client).putObject(
            any(PutObjectRequest.class),
            any(RequestBody.class)
        );
    }

    @Test
    void uploadImage_withUnsupportedType_shouldThrowException() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.gif", "image/gif",
            new byte[] {1, 2, 3}
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> storageService.uploadImage(file)
        );

        verifyNoInteractions(s3Client);
    }

    @Test
    void uploadImage_whenS3Fails_shouldThrowImageStorageException() {
        MockMultipartFile file = new MockMultipartFile(
            "image", "test.png", "image/png",
            new byte[] {1, 2, 3}
        );

        when(s3Client.putObject(
            any(PutObjectRequest.class),
            any(RequestBody.class)
        )).thenThrow(S3Exception.builder()
            .message("S3 upload failed")
            .statusCode(500)
            .build());

        assertThrows(
            ImageStorageException.class,
            () -> storageService.uploadImage(file)
        );
    }

    @Test
    void getImage_shouldReturnStoredImage() {
        byte[] imageData = {1, 2, 3, 4};

        GetObjectResponse response = GetObjectResponse.builder()
            .contentType("image/png")
            .build();

        ResponseBytes<GetObjectResponse> responseBytes =
            ResponseBytes.fromByteArray(response, imageData);

        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
            .thenReturn(responseBytes);

        StoredImage result = storageService.getImage("test.png");

        assertArrayEquals(imageData, result.data());
        assertEquals("image/png", result.contentType());

        verify(s3Client).getObjectAsBytes(
            any(GetObjectRequest.class)
        );
    }

    @Test
    void deleteImage_shouldDeleteObjectFromS3() {
        storageService.deleteImage("test.png");

        verify(s3Client).deleteObject(
            any(DeleteObjectRequest.class)
        );
    }
}
