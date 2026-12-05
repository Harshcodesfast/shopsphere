package com.ecommerce.product.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;

public interface ProductService {

	ProductResponse addProduct(ProductRequest request);

	Page<ProductResponse> getAllProducts(Pageable pageable);

	ProductResponse getProductById(Long id);

	List<ProductResponse> searchProducts(String keyword);

	List<ProductResponse> getProductsByBrand(String brand);

	List<ProductResponse> getAvailableProducts();

	ProductResponse updateProduct(Long id, ProductRequest request);

	List<ProductResponse> getProductsNeedingRestock(Integer threshold);

	List<ProductResponse> getOutOfStockProducts();

	void deleteProduct(Long id);
	
	ProductResponse uploadProductImage(Long id, MultipartFile file);

	StoredImage getProductImage(Long id);

    void deleteProductImage(Long id);
    
    boolean reserveStock(
    	    Long productId,
    	    String operationId,
    	    Integer quantity
    	);

    	void releaseStock(
    	    Long productId,
    	    String operationId,
    	    Integer quantity
    	);
	
}