
package com.ecommerce.product.service;

import org.springframework.web.multipart.MultipartFile;

public interface ImageStorageService {

    String uploadImage(MultipartFile file);

    StoredImage getImage(String imageKey);

    void deleteImage(String imageKey);
}
