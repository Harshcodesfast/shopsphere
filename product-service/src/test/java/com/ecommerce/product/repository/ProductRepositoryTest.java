
package com.ecommerce.product.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import com.ecommerce.product.entity.Category;
import com.ecommerce.product.entity.Product;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProductRepositoryTest {

	@Container
	@ServiceConnection
	static final MySQLContainer mysql = new MySQLContainer("mysql:8.0.45");

	@Autowired
	private ProductRepository productRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	private Category electronics;
	private Category clothing;

	private Product iphone;
	private Product samsung;
	private Product shirt;
	private Product outOfStock;

	@BeforeEach
	void setUp() {

		electronics = new Category();
		electronics.setName("Electronics");
		electronics.setDescription("Electronic products");
		electronics = categoryRepository.save(electronics);

		clothing = new Category();
		clothing.setName("Clothing");
		clothing.setDescription("Clothing products");
		clothing = categoryRepository.save(clothing);

		iphone = createProduct("iPhone 17", "Apple", "79999.00", 20, true, electronics);

		samsung = createProduct("Galaxy S25", "Samsung", "69999.00", 3, true, electronics);

		shirt = createProduct("Cotton Shirt", "Nike", "1999.00", 10, true, clothing);

		outOfStock = createProduct("Old Phone", "Nokia", "9999.00", 0, false, electronics);

		productRepository.saveAll(List.of(iphone, samsung, shirt, outOfStock));

		productRepository.flush();
	}

	private Product createProduct(String name, String brand, String price, int stock, boolean available,
			Category category) {

		Product product = new Product();
		product.setName(name);
		product.setBrand(brand);
		product.setDescription(name + " description");
		product.setPrice(new BigDecimal(price));
		product.setStockQuantity(stock);
		product.setAvailable(available);
		product.setCategory(category);

		return product;
	}

	@Test
	void findByNameContainingIgnoreCase_shouldFindMatchingProducts() {

		List<Product> result = productRepository.findByNameContainingIgnoreCase("IPHONE");

		assertEquals(1, result.size());
		assertEquals("iPhone 17", result.get(0).getName());
	}

	@Test
	void findByBrandIgnoreCase_shouldFindMatchingProducts() {

		List<Product> result = productRepository.findByBrandIgnoreCase("apple");

		assertEquals(1, result.size());
		assertEquals("Apple", result.get(0).getBrand());
	}

	@Test
	void findByAvailableTrue_shouldReturnOnlyAvailableProducts() {

		List<Product> result = productRepository.findByAvailableTrue();

		assertEquals(3, result.size());
		assertTrue(result.stream().allMatch(Product::getAvailable));
	}

	@Test
	void findProductsByPriceRange_shouldReturnProductsInRange() {

		List<Product> result = productRepository.findProductsByPriceRange(new BigDecimal("10000"),
				new BigDecimal("80000"));

		assertEquals(2, result.size());

		assertTrue(result.stream().allMatch(product -> product.getPrice().compareTo(new BigDecimal("10000")) >= 0
				&& product.getPrice().compareTo(new BigDecimal("80000")) <= 0));
	}

	@Test
	void findProductsByCategory_shouldFilterByCategory() {

		List<Product> result = productRepository.findProductsByCategory(electronics.getId());

		assertEquals(3, result.size());
	}

	@Test
	void findByIdWithCategory_shouldFetchCategory() {

		Product result = productRepository.findByIdWithCategory(iphone.getId()).orElseThrow();

		assertEquals("Electronics", result.getCategory().getName());
	}

	@Test
	void findProductsByCategoryName_shouldReturnMatchingProducts() {

		List<Product> result = productRepository.findProductsByCategoryName("Electronics");

		assertEquals(3, result.size());
	}

	@Test
	void findProductsNeedingRestock_shouldReturnLowStockProducts() {

		List<Product> result = productRepository.findProductsNeedingRestock(5);

		assertEquals(1, result.size());
		assertEquals("Galaxy S25", result.get(0).getName());
	}

	@Test
	void findOutOfStockProducts_shouldReturnZeroStockProducts() {

		List<Product> result = productRepository.findOutOfStockProducts();

		assertEquals(1, result.size());
		assertEquals("Old Phone", result.get(0).getName());
	}

	@Test
	void getCategoryProductCounts_shouldReturnCorrectCounts() {

		List<Object[]> result = productRepository.getCategoryProductCounts();

		assertEquals(2, result.size());

		Object[] electronicsCount = result.stream().filter(row -> "Electronics".equals(row[0])).findFirst()
				.orElseThrow();

		assertEquals(3L, ((Number) electronicsCount[1]).longValue());
	}

	@Test
	void findAllWithCategory_shouldReturnPaginatedProducts() {

		Page<Product> result = productRepository.findAllWithCategory(PageRequest.of(0, 2));

		assertEquals(2, result.getContent().size());
		assertEquals(4, result.getTotalElements());
		assertEquals(2, result.getTotalPages());
	}

	@Test
	void existsByCategoryId_shouldDetectCategoryUsage() {

		assertTrue(productRepository.existsByCategory_Id(electronics.getId()));

		assertFalse(productRepository.existsByCategory_Id(999L));
	}

	@Test
	void categoryRepository_shouldSaveAndRetrieveCategory() {

		Category category = new Category();
		category.setName("Home Appliances");
		category.setDescription("Home appliances");

		Category saved = categoryRepository.saveAndFlush(category);

		Category result = categoryRepository.findById(saved.getId()).orElseThrow();

		assertEquals("Home Appliances", result.getName());
	}
}
