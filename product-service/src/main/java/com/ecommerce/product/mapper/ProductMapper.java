package com.ecommerce.product.mapper;

import org.springframework.stereotype.Component;

import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.entity.Product;

@Component
public class ProductMapper {

    public Product toEntity(ProductRequest request) {

        Product product = new Product();

        product.setName(request.name());
        product.setBrand(request.brand());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
        product.setAvailable(request.available());

        return product;
    }

    public ProductResponse toResponse(Product product) {

        return new ProductResponse(
            product.getId(),
            product.getName(),
            product.getBrand(),
            product.getDescription(),
            product.getPrice(),
            product.getStockQuantity(),
            product.getAvailable(),
            product.getImageKey(),
            product.getCategory().getId(),
            product.getCategory().getName()
        );
    }
}