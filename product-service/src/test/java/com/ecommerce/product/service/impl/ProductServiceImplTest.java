
package com.ecommerce.product.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockMultipartFile;

import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.entity.Category;
import com.ecommerce.product.entity.Product;
import com.ecommerce.product.exception.CategoryNotFoundException;
import com.ecommerce.product.exception.ProductNotFoundException;
import com.ecommerce.product.mapper.ProductMapper;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.service.ImageCleanupTaskService;
import com.ecommerce.product.service.ImageStorageService;
import com.ecommerce.product.service.StoredImage;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private ImageStorageService imageStorageService;

    @Mock
    private ImageValidator imageValidator;

    @Mock
    private ImageCleanupTaskService imageCleanupTaskService;

    @InjectMocks
    private ProductServiceImpl productService;

    private Product product;
    private Category category;
    private ProductRequest request;
    private ProductResponse response;

    @BeforeEach
    void setUp() {

        category = new Category();
        category.setId(1L);
        category.setName("Electronics");

        product = new Product();
        product.setId(10L);
        product.setName("iPhone 17");
        product.setBrand("Apple");
        product.setDescription("Smartphone");
        product.setPrice(new BigDecimal("79999.00"));
        product.setStockQuantity(20);
        product.setAvailable(true);
        product.setCategory(category);

        request = new ProductRequest(
                "iPhone 17",
                "Apple",
                "Smartphone",
                new BigDecimal("79999.00"),
                20,
                true,
                1L
        );

        response = new ProductResponse(
                10L,
                "iPhone 17",
                "Apple",
                "Smartphone",
                new BigDecimal("79999.00"),
                20,
                true,
                null,
                1L,
                "Electronics"
        );
    }

    // CREATE

    @Test
    void addProduct_shouldSaveProductSuccessfully() {

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productMapper.toEntity(request))
                .thenReturn(product);

        when(productRepository.save(product))
                .thenReturn(product);

        when(productMapper.toResponse(product))
                .thenReturn(response);

        ProductResponse result = productService.addProduct(request);

        assertEquals(response, result);
        assertEquals(category, product.getCategory());

        verify(productRepository).save(product);
    }

    @Test
    void addProduct_shouldThrowWhenCategoryDoesNotExist() {

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                CategoryNotFoundException.class,
                () -> productService.addProduct(request)
        );

        verify(productRepository, never()).save(any());
    }

    // READ

    @Test
    void getProductById_shouldReturnProduct() {

        when(productRepository.findByIdWithCategory(10L))
                .thenReturn(Optional.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        ProductResponse result = productService.getProductById(10L);

        assertEquals(response, result);
    }

    @Test
    void getProductById_shouldThrowWhenProductDoesNotExist() {

        when(productRepository.findByIdWithCategory(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ProductNotFoundException.class,
                () -> productService.getProductById(99L)
        );
    }

    @Test
    void getAllProducts_shouldReturnPageOfProducts() {

        PageRequest pageable = PageRequest.of(0, 10);

        Page<Product> productPage =
                new PageImpl<>(List.of(product), pageable, 1);

        when(productRepository.findAllWithCategory(pageable))
                .thenReturn(productPage);

        when(productMapper.toResponse(product))
                .thenReturn(response);

        Page<ProductResponse> result =
                productService.getAllProducts(pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals(response, result.getContent().get(0));
    }

    // SEARCH

    @Test
    void searchProducts_shouldReturnMatchingProducts() {

        when(productRepository.findByNameContainingIgnoreCase("iphone"))
                .thenReturn(List.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        List<ProductResponse> result =
                productService.searchProducts("iphone");

        assertEquals(1, result.size());
        assertEquals(response, result.get(0));
    }

    @Test
    void getProductsByBrand_shouldReturnMatchingProducts() {

        when(productRepository.findByBrandIgnoreCase("Apple"))
                .thenReturn(List.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        List<ProductResponse> result =
                productService.getProductsByBrand("Apple");

        assertEquals(1, result.size());
    }

    @Test
    void getAvailableProducts_shouldReturnAvailableProducts() {

        when(productRepository.findByAvailableTrue())
                .thenReturn(List.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        List<ProductResponse> result =
                productService.getAvailableProducts();

        assertEquals(1, result.size());
        verify(productRepository).findByAvailableTrue();
    }

    // UPDATE

    @Test
    void updateProduct_shouldUpdateExistingProduct() {

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productRepository.save(product))
                .thenReturn(product);

        when(productMapper.toResponse(product))
                .thenReturn(response);

        ProductResponse result =
                productService.updateProduct(10L, request);

        assertEquals("iPhone 17", product.getName());
        assertEquals("Apple", product.getBrand());
        assertEquals(category, product.getCategory());

        assertEquals(response, result);

        verify(productRepository).save(product);
    }

    @Test
    void updateProduct_shouldThrowWhenProductDoesNotExist() {

        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ProductNotFoundException.class,
                () -> productService.updateProduct(99L, request)
        );

        verify(productRepository, never()).save(any());
    }

    @Test
    void updateProduct_shouldThrowWhenCategoryDoesNotExist() {

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                CategoryNotFoundException.class,
                () -> productService.updateProduct(10L, request)
        );

        verify(productRepository, never()).save(any());
    }

    // DELETE

    @Test
    void deleteProduct_shouldDeleteProduct() {

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        productService.deleteProduct(10L);

        verify(productRepository).delete(product);
        verify(imageCleanupTaskService, never())
                .scheduleDeletion(anyString());
    }

    @Test
    void deleteProduct_shouldScheduleImageCleanup() {

        product.setImageKey("products/iphone.webp");

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        productService.deleteProduct(10L);

        verify(imageCleanupTaskService)
                .scheduleDeletion("products/iphone.webp");

        verify(productRepository).delete(product);
    }

    @Test
    void deleteProduct_shouldThrowWhenProductDoesNotExist() {

        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                ProductNotFoundException.class,
                () -> productService.deleteProduct(99L)
        );

        verify(productRepository, never()).delete(any());
    }

    // STOCK QUERIES

    @Test
    void getProductsNeedingRestock_shouldReturnLowStockProducts() {

        when(productRepository.findProductsNeedingRestock(5))
                .thenReturn(List.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        List<ProductResponse> result =
                productService.getProductsNeedingRestock(5);

        assertEquals(1, result.size());
        verify(productRepository).findProductsNeedingRestock(5);
    }

    @Test
    void getOutOfStockProducts_shouldReturnOutOfStockProducts() {

        when(productRepository.findOutOfStockProducts())
                .thenReturn(List.of(product));

        when(productMapper.toResponse(product))
                .thenReturn(response);

        List<ProductResponse> result =
                productService.getOutOfStockProducts();

        assertEquals(1, result.size());
        verify(productRepository).findOutOfStockProducts();
    }

    // IMAGE OPERATIONS

    @Test
    void getProductImage_shouldReturnStoredImage() {

        StoredImage storedImage =
                new StoredImage(new byte[] {1, 2, 3}, "image/png");

        product.setImageKey("products/iphone.png");

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        when(imageStorageService.getImage("products/iphone.png"))
                .thenReturn(storedImage);

        StoredImage result = productService.getProductImage(10L);

        assertSame(storedImage, result);
    }

    @Test
    void getProductImage_shouldThrowWhenImageDoesNotExist() {

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        assertThrows(
                ProductNotFoundException.class,
                () -> productService.getProductImage(10L)
        );

        verify(imageStorageService, never()).getImage(anyString());
    }

    @Test
    void deleteProductImage_shouldScheduleCleanupAndClearImageKey() {

        product.setImageKey("products/iphone.png");

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        productService.deleteProductImage(10L);

        assertNull(product.getImageKey());

        verify(imageCleanupTaskService)
                .scheduleDeletion("products/iphone.png");

        verify(productRepository).save(product);
    }

    @Test
    void deleteProductImage_shouldDoNothingWhenImageIsAbsent() {

        when(productRepository.findById(10L))
                .thenReturn(Optional.of(product));

        productService.deleteProductImage(10L);

        verify(imageCleanupTaskService, never())
                .scheduleDeletion(anyString());

        verify(productRepository, never()).save(any());
    }
}
