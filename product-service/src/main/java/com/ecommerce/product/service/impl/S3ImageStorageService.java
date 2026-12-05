
package com.ecommerce.product.service.impl;

import java.io.IOException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.product.exception.ImageStorageException;
import com.ecommerce.product.service.ImageStorageService;
import com.ecommerce.product.service.StoredImage;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
public class S3ImageStorageService implements ImageStorageService {

	private final S3Client s3Client;

	@Value("${storage.s3.bucket}")
	private String bucket;

	public S3ImageStorageService(S3Client s3Client) {
		this.s3Client = s3Client;
	}


@Override
public String uploadImage(MultipartFile file) {

    String extension = switch (file.getContentType()) {
        case "image/jpeg" -> ".jpg";
        case "image/png" -> ".png";
        case "image/webp" -> ".webp";
        default -> throw new IllegalArgumentException("Unsupported image type");
    };

    String imageKey = UUID.randomUUID() + extension;

    try {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(imageKey)
                .contentType(file.getContentType())
                .build();

        s3Client.putObject(request, RequestBody.fromBytes(file.getBytes()));

        return imageKey;

    } catch (IOException | software.amazon.awssdk.core.exception.SdkException e) {
		throw new ImageStorageException("Failed to upload image", e);
    }
}

	@Override
	public StoredImage getImage(String imageKey) {

		GetObjectRequest request = GetObjectRequest.builder().bucket(bucket).key(imageKey).build();

		ResponseBytes<GetObjectResponse> response = s3Client.getObjectAsBytes(request);

		String contentType = response.response().contentType();

		return new StoredImage(response.asByteArray(), contentType);
	}

	@Override
	public void deleteImage(String imageKey) {

		DeleteObjectRequest request = DeleteObjectRequest.builder().bucket(bucket).key(imageKey).build();

		s3Client.deleteObject(request);
	}
}
