
package com.ecommerce.product.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import com.ecommerce.product.entity.Category;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(
        replace = AutoConfigureTestDatabase.Replace.NONE)
class CategoryRepositoryTest {

    @Container
    @ServiceConnection
    static final MySQLContainer mysql =
            new MySQLContainer("mysql:8.0.45");

    @Autowired
    private CategoryRepository categoryRepository;

    private Category category;

    @BeforeEach
    void setUp() {
        category = new Category();
        category.setName("Electronics");
        category.setDescription("Electronic products");
    }

    @Test
    void saveCategory_shouldPersistCategory() {

        Category saved = categoryRepository.saveAndFlush(category);

        assertNotNull(saved.getId());
        assertEquals("Electronics", saved.getName());
    }

    @Test
    void findById_shouldReturnCategory() {

        Category saved = categoryRepository.saveAndFlush(category);

        Category result = categoryRepository
                .findById(saved.getId())
                .orElseThrow();

        assertEquals("Electronics", result.getName());
        assertEquals("Electronic products", result.getDescription());
    }

    @Test
    void findAll_shouldReturnAllCategories() {

        Category second = new Category();
        second.setName("Clothing");
        second.setDescription("Clothing products");

        categoryRepository.saveAllAndFlush(List.of(category, second));

        List<Category> result = categoryRepository.findAll();

        assertEquals(2, result.size());
    }

    @Test
    void updateCategory_shouldPersistChanges() {

        Category saved = categoryRepository.saveAndFlush(category);

        saved.setName("Electronics & Gadgets");
        saved.setDescription("Updated description");

        categoryRepository.saveAndFlush(saved);

        Category updated = categoryRepository
                .findById(saved.getId())
                .orElseThrow();

        assertEquals("Electronics & Gadgets", updated.getName());
        assertEquals("Updated description", updated.getDescription());
    }

    @Test
    void deleteCategory_shouldRemoveCategory() {

        Category saved = categoryRepository.saveAndFlush(category);

        categoryRepository.delete(saved);
        categoryRepository.flush();

        assertFalse(categoryRepository.existsById(saved.getId()));
    }

    @Test
    void saveCategory_shouldRejectDuplicateNames() {

        categoryRepository.saveAndFlush(category);

        Category duplicate = new Category();
        duplicate.setName("Electronics");
        duplicate.setDescription("Duplicate category");

        assertThrows(
                RuntimeException.class,
                () -> categoryRepository.saveAndFlush(duplicate)
        );
    }
}
