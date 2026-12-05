package com.ecommerce.product.service.impl;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.entity.Category;
import com.ecommerce.product.entity.InventoryOperation;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.enums.InventoryOperationType;
import com.ecommerce.product.exception.CategoryNotFoundException;
import com.ecommerce.product.exception.ProductNotFoundException;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.InventoryOperationRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.service.ImageCleanupTaskService;
import com.ecommerce.product.service.ImageStorageService;
import com.ecommerce.product.service.ProductService;
import com.ecommerce.product.service.StoredImage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class ProductServiceImpl implements ProductService {

	private final ProductRepository productRepository;
	private final CategoryRepository categoryRepository;
	private final ProductMapper productMapper;
	private final ImageStorageService imageStorageService;
	private final ImageValidator imageValidator;
	private final ImageCleanupTaskService imageCleanupTaskService;
	private final InventoryOperationRepository inventoryOperationRepository;

	// CREATE
	@Override
	public ProductResponse addProduct(ProductRequest request) {

		Category category = categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new CategoryNotFoundException("Category not found"));

		Product product = productMapper.toEntity(request);

		product.setCategory(category);

		Product savedProduct = productRepository.save(product);

		return productMapper.toResponse(savedProduct);
	}

	@Override
	@Transactional(readOnly = true)
	public Page<ProductResponse> getAllProducts(Pageable pageable) {

		return productRepository.findAllWithCategory(pageable).map(productMapper::toResponse);
	}

	@Override
	@Transactional(readOnly = true)
	public ProductResponse getProductById(Long id) {

		Product product = productRepository.findByIdWithCategory(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		return productMapper.toResponse(product);
	}

	// SEARCH BY NAME
	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> searchProducts(String keyword) {

		return productRepository.findByNameContainingIgnoreCase(keyword).stream().map(productMapper::toResponse)
				.toList();
	}

	// SEARCH BY BRAND
	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> getProductsByBrand(String brand) {

		return productRepository.findByBrandIgnoreCase(brand).stream().map(productMapper::toResponse).toList();
	}

	// GET AVAILABLE PRODUCTS
	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> getAvailableProducts() {

		return productRepository.findByAvailableTrue().stream().map(productMapper::toResponse).toList();
	}

	@Override
	@Transactional
	public boolean reserveStock(Long productId, String operationId, Integer quantity) {

		validateStockRequest(operationId, quantity);

		productRepository.findByIdForStockUpdate(productId)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		var existing = inventoryOperationRepository.findByOperationId(operationId);

		if (existing.isPresent()) {
			validateExistingOperation(existing.get(), productId, quantity, InventoryOperationType.RESERVE);
			return true;
		}

		int updatedRows = productRepository.reserveStock(productId, quantity);

		if (updatedRows == 0) {
			return false;
		}

		inventoryOperationRepository
				.save(new InventoryOperation(operationId, productId, quantity, InventoryOperationType.RESERVE));

		return true;
	}

	@Override
	@Transactional
	public void releaseStock(Long productId, String operationId, Integer quantity) {

		validateStockRequest(operationId, quantity);

		productRepository.findByIdForStockUpdate(productId)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		var existing = inventoryOperationRepository.findByOperationId(operationId);

		if (existing.isPresent()) {
			validateExistingOperation(existing.get(), productId, quantity, InventoryOperationType.RELEASE);
			return;
		}

		int updatedRows = productRepository.releaseStock(productId, quantity);

		if (updatedRows == 0) {
			throw new ProductNotFoundException("Product not found");
		}

		inventoryOperationRepository
				.save(new InventoryOperation(operationId, productId, quantity, InventoryOperationType.RELEASE));
	}

	// UPDATE
	@Override
	public ProductResponse updateProduct(Long id, ProductRequest request) {

		Product existingProduct = productRepository.findById(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		Category category = categoryRepository.findById(request.categoryId())
				.orElseThrow(() -> new CategoryNotFoundException("category not found"));

		existingProduct.setName(request.name());
		existingProduct.setBrand(request.brand());
		existingProduct.setDescription(request.description());
		existingProduct.setPrice(request.price());
		existingProduct.setStockQuantity(request.stockQuantity());
		existingProduct.setAvailable(request.available());
		existingProduct.setCategory(category);

		Product updatedProduct = productRepository.save(existingProduct);

		return productMapper.toResponse(updatedProduct);
	}

	// DELETE

	@Override
	public void deleteProduct(Long id) {

		Product product = productRepository.findById(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		String imageKey = product.getImageKey();

		if (imageKey != null) {
			imageCleanupTaskService.scheduleDeletion(imageKey);
		}

		productRepository.delete(product);
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> getProductsNeedingRestock(Integer threshold) {
		return productRepository.findProductsNeedingRestock(threshold).stream().map(productMapper::toResponse).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> getOutOfStockProducts() {
		return productRepository.findOutOfStockProducts().stream().map(productMapper::toResponse).toList();
	}

	// UPLOAD OR REPLACE PRODUCT IMAGE

	@Override
	public ProductResponse uploadProductImage(Long id, MultipartFile file) {

		Product product = productRepository.findByIdWithCategory(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		String oldImageKey = product.getImageKey();

		imageValidator.validate(file);

		String newImageKey = imageStorageService.uploadImage(file);

		// Clean up the new image if the database transaction rolls back
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCompletion(int status) {
				if (status != TransactionSynchronization.STATUS_COMMITTED) {
					try {
						imageStorageService.deleteImage(newImageKey);
					} catch (Exception ex) {
						log.error("Failed to clean up uploaded image: {}", newImageKey, ex);
					}
				}
			}
		});

		// Schedule old image deletion after the transaction commits
		if (oldImageKey != null) {
			imageCleanupTaskService.scheduleDeletion(oldImageKey);
		}

		product.setImageKey(newImageKey);

		Product updatedProduct = productRepository.save(product);

		return productMapper.toResponse(updatedProduct);
	}

	// GET PRODUCT IMAGE
	@Override
	@Transactional(readOnly = true)
	public StoredImage getProductImage(Long id) {

		Product product = productRepository.findById(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		if (product.getImageKey() == null) {
			throw new ProductNotFoundException("Product image not found");
		}

		return imageStorageService.getImage(product.getImageKey());
	}

	// DELETE PRODUCT IMAGE

	@Override
	public void deleteProductImage(Long id) {

		Product product = productRepository.findById(id)
				.orElseThrow(() -> new ProductNotFoundException("Product not found"));

		String imageKey = product.getImageKey();

		if (imageKey != null) {

			imageCleanupTaskService.scheduleDeletion(imageKey);

			product.setImageKey(null);

			productRepository.save(product);
		}
	}

	private void validateStockRequest(String operationId, Integer quantity) {

		if (operationId == null || operationId.isBlank()) {
			throw new IllegalArgumentException("Operation ID is required");
		}

		if (quantity == null || quantity <= 0) {
			throw new IllegalArgumentException("Quantity must be greater than zero");
		}
	}

	private void validateExistingOperation(InventoryOperation existing, Long productId, Integer quantity,
			InventoryOperationType operationType) {

		if (!existing.getProductId().equals(productId) || !existing.getQuantity().equals(quantity)
				|| existing.getOperationType() != operationType) {

			throw new IllegalArgumentException("Operation ID was already used with different stock details");
		}
	}

}