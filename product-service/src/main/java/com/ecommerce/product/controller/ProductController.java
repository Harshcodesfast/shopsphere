package com.ecommerce.product.controller;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.MediaType;

import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.dto.StockReservationRequest;
import com.ecommerce.product.security.InternalServiceKeyValidator;
import com.ecommerce.product.service.ProductService;
import com.ecommerce.product.service.StoredImage;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

	private final ProductService productService;
	private final InternalServiceKeyValidator internalServiceKeyValidator;

	// GET ALL
	@GetMapping("/paginated")
	public Page<ProductResponse> getProducts(
			@PageableDefault(size = 10, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {

		return productService.getAllProducts(pageable);
	}

	// GET BY ID
	@GetMapping("/{id:\\d+}")
	public ProductResponse getProductById(@PathVariable Long id) {
		return productService.getProductById(id);
	}

	// SEARCH BY NAME
	@GetMapping("/search")
	public List<ProductResponse> searchProducts(@RequestParam String keyword) {
		return productService.searchProducts(keyword);
	}

	// SEARCH BY BRAND
	@GetMapping("/brand/{brand}")
	public List<ProductResponse> getProductsByBrand(@PathVariable String brand) {
		return productService.getProductsByBrand(brand);
	}

	// AVAILABLE PRODUCTS
	@GetMapping("/available")
	public List<ProductResponse> getAvailableProducts() {
		return productService.getAvailableProducts();
	}

	// CREATE
	@PostMapping
	public ResponseEntity<ProductResponse> addProduct(@Valid @RequestBody ProductRequest request) {

		ProductResponse response = productService.addProduct(request);

		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	@PostMapping("/{id:\\d+}/release")
	public ResponseEntity<Void> releaseStock(@PathVariable Long id,
			@RequestHeader(value = "X-Internal-Api-Key", required = false) String apiKey,
			@Valid @RequestBody StockReservationRequest request) {

		validateInternalService(apiKey);

		productService.releaseStock(id, request.operationId(), request.quantity());

		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{id:\\d+}/reserve")
	public ResponseEntity<Void> reserveStock(@PathVariable Long id,
			@RequestHeader(value = "X-Internal-Api-Key", required = false) String apiKey,
			@Valid @RequestBody StockReservationRequest request) {

		validateInternalService(apiKey);

		boolean reserved = productService.reserveStock(id, request.operationId(), request.quantity());

		if (!reserved) {
			return ResponseEntity.status(HttpStatus.CONFLICT).build();
		}

		return ResponseEntity.noContent().build();
	}

	// UPDATE
	@PutMapping("/{id:\\d+}")
	public ProductResponse updateProduct(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {

		return productService.updateProduct(id, request);
	}

	// DELETE
	@DeleteMapping("/{id:\\d+}")
	public ResponseEntity<Void> deleteProduct(@PathVariable Long id) {

		productService.deleteProduct(id);

		return ResponseEntity.noContent().build();
	}

	@GetMapping("/inventory/low-stock")
	public List<ProductResponse> getProductsNeedingRestock(
			@RequestParam(defaultValue = "5") @jakarta.validation.constraints.PositiveOrZero Integer threshold) {

		return productService.getProductsNeedingRestock(threshold);
	}

	@GetMapping("/inventory/out-of-stock")
	public List<ProductResponse> getOutOfStockProducts() {
		return productService.getOutOfStockProducts();
	}

	// UPLOAD OR REPLACE PRODUCT IMAGE
	@PostMapping(value = "/{id:\\d+}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ProductResponse uploadProductImage(@PathVariable Long id, @RequestParam("image") MultipartFile image) {

		return productService.uploadProductImage(id, image);
	}

	@GetMapping("/{id:\\d+}/image")
	public ResponseEntity<byte[]> getProductImage(@PathVariable Long id) {

		StoredImage image = productService.getProductImage(id);

		MediaType contentType = image.contentType() != null ? MediaType.parseMediaType(image.contentType())
				: MediaType.APPLICATION_OCTET_STREAM;

		return ResponseEntity.ok().contentType(contentType).body(image.data());
	}

	// DELETE PRODUCT IMAGE
	@DeleteMapping("/{id:\\d+}/image")
	public ResponseEntity<Void> deleteProductImage(@PathVariable Long id) {

		productService.deleteProductImage(id);

		return ResponseEntity.noContent().build();
	}

	private void validateInternalService(String apiKey) {

		if (!internalServiceKeyValidator.isValid(apiKey)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only trusted services can access inventory operations");
		}
	}

}