
package com.ecommerce.product.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.exception.GlobalExceptionHandler;
import com.ecommerce.product.exception.ProductNotFoundException;
import com.ecommerce.product.service.ProductService;
import com.ecommerce.product.service.StoredImage;

@WebMvcTest(ProductController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ProductControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ProductService productService;

	private ProductResponse sampleResponse() {
		return new ProductResponse(10L, "iPhone 17", "Apple", "Smartphone", new BigDecimal("79999.00"), 20, true, null,
				1L, "Electronics");
	}

	@Test
	void addProduct_shouldReturnCreated() throws Exception {

		when(productService.addProduct(any())).thenReturn(sampleResponse());

		mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
				{
				  "name": "iPhone 17",
				  "brand": "Apple",
				  "description": "Smartphone",
				  "price": 79999.00,
				  "stockQuantity": 20,
				  "available": true,
				  "categoryId": 1
				}
				""")).andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(10))
				.andExpect(jsonPath("$.name").value("iPhone 17"))
				.andExpect(jsonPath("$.categoryName").value("Electronics"));
	}

	@Test
	void addProduct_shouldReturnBadRequestForInvalidRequest() throws Exception {

		mockMvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
				{
				  "name": "",
				  "brand": "",
				  "price": 0,
				  "stockQuantity": -1,
				  "available": true,
				  "categoryId": 0
				}
				""")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));

		verifyNoInteractions(productService);
	}

	@Test
	void getProductById_shouldReturnProduct() throws Exception {

		when(productService.getProductById(10L)).thenReturn(sampleResponse());

		mockMvc.perform(get("/api/products/10")).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(10))
				.andExpect(jsonPath("$.brand").value("Apple"));
	}

	@Test
	void getProductById_shouldReturnNotFound() throws Exception {

		when(productService.getProductById(99L)).thenThrow(new ProductNotFoundException("Product not found"));

		mockMvc.perform(get("/api/products/99")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404)).andExpect(jsonPath("$.message").value("Product not found"));
	}

	@Test
	void searchProducts_shouldReturnMatchingProducts() throws Exception {

		when(productService.searchProducts("iphone")).thenReturn(List.of(sampleResponse()));

		mockMvc.perform(get("/api/products/search").param("keyword", "iphone")).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("iPhone 17"));
	}

	@Test
	void getProductsByBrand_shouldReturnMatchingProducts() throws Exception {

		when(productService.getProductsByBrand("Apple")).thenReturn(List.of(sampleResponse()));

		mockMvc.perform(get("/api/products/brand/Apple")).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].brand").value("Apple"));
	}

	@Test
	void getAvailableProducts_shouldReturnProducts() throws Exception {

		when(productService.getAvailableProducts()).thenReturn(List.of(sampleResponse()));

		mockMvc.perform(get("/api/products/available")).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void getProducts_shouldReturnPaginatedProducts() throws Exception {

		Page<ProductResponse> page = new PageImpl<>(List.of(sampleResponse()), PageRequest.of(0, 10), 1);

		when(productService.getAllProducts(any())).thenReturn(page);

		mockMvc.perform(get("/api/products/paginated").param("page", "0").param("size", "10"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.content[0].name").value("iPhone 17"))
				.andExpect(jsonPath("$.totalElements").value(1));
	}

	@Test
	void deleteProduct_shouldReturnNoContent() throws Exception {

		doNothing().when(productService).deleteProduct(10L);

		mockMvc.perform(delete("/api/products/10")).andExpect(status().isNoContent());

		verify(productService).deleteProduct(10L);
	}

	@Test
	void getLowStockProducts_shouldReturnProducts() throws Exception {

		when(productService.getProductsNeedingRestock(5)).thenReturn(List.of(sampleResponse()));

		mockMvc.perform(get("/api/products/inventory/low-stock").param("threshold", "5")).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void getOutOfStockProducts_shouldReturnProducts() throws Exception {

		when(productService.getOutOfStockProducts()).thenReturn(List.of());

		mockMvc.perform(get("/api/products/inventory/out-of-stock")).andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void uploadProductImage_shouldReturnUpdatedProduct() throws Exception {

		when(productService.uploadProductImage(eq(10L), any())).thenReturn(sampleResponse());

		MockMultipartFile image = new MockMultipartFile("image", "phone.png", "image/png", new byte[] { 1, 2, 3 });

		mockMvc.perform(multipart("/api/products/10/image").file(image)).andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(10));
	}

	@Test
	void getProductImage_shouldReturnImageBytes() throws Exception {

		StoredImage image = new StoredImage(new byte[] { 1, 2, 3 }, "image/png");

		when(productService.getProductImage(10L)).thenReturn(image);

		mockMvc.perform(get("/api/products/10/image")).andExpect(status().isOk())
				.andExpect(content().contentType("image/png")).andExpect(content().bytes(new byte[] { 1, 2, 3 }));
	}

	@Test
	void deleteProductImage_shouldReturnNoContent() throws Exception {

		doNothing().when(productService).deleteProductImage(10L);

		mockMvc.perform(delete("/api/products/10/image")).andExpect(status().isNoContent());

		verify(productService).deleteProductImage(10L);
	}
}
