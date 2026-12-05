
package com.ecommerce.product.service.impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.ecommerce.product.dto.CategoryRequest;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.entity.Category;
import com.ecommerce.product.exception.CategoryInUseException;
import com.ecommerce.product.exception.CategoryNotFoundException;
import com.ecommerce.product.mapper.CategoryMapper;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;

@ExtendWith(MockitoExtension.class)
class CategoryServiceImplTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private CategoryMapper categoryMapper;

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private CategoryServiceImpl categoryService;

    private Category category;
    private CategoryRequest request;
    private CategoryResponse response;

    @BeforeEach
    void setUp() {

        category = new Category();
        category.setId(1L);
        category.setName("Electronics");
        category.setDescription("Electronic products");

        request = new CategoryRequest(
                "Electronics",
                "Electronic products"
        );

        response = new CategoryResponse(
                1L,
                "Electronics",
                "Electronic products"
        );
    }

    // CREATE
    @Test
    void addCategory_shouldSaveCategorySuccessfully() {

        when(categoryMapper.toEntity(request))
                .thenReturn(category);

        when(categoryRepository.save(category))
                .thenReturn(category);

        when(categoryMapper.toResponse(category))
                .thenReturn(response);

        CategoryResponse result =
                categoryService.addCategory(request);

        assertEquals(response, result);

        verify(categoryRepository).save(category);
    }

    // READ
    @Test
    void getAllCategories_shouldReturnAllCategories() {

        Category secondCategory = new Category();
        secondCategory.setId(2L);
        secondCategory.setName("Clothing");

        CategoryResponse secondResponse =
                new CategoryResponse(2L, "Clothing", null);

        when(categoryRepository.findAll())
                .thenReturn(List.of(category, secondCategory));

        when(categoryMapper.toResponse(category))
                .thenReturn(response);

        when(categoryMapper.toResponse(secondCategory))
                .thenReturn(secondResponse);

        List<CategoryResponse> result =
                categoryService.getAllCategories();

        assertEquals(2, result.size());
        assertEquals(response, result.get(0));
        assertEquals(secondResponse, result.get(1));
    }

    @Test
    void getCategoryById_shouldReturnCategory() {

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryMapper.toResponse(category))
                .thenReturn(response);

        CategoryResponse result =
                categoryService.getCategoryById(1L);

        assertEquals(response, result);
    }

    @Test
    void getCategoryById_shouldThrowWhenCategoryDoesNotExist() {

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                CategoryNotFoundException.class,
                () -> categoryService.getCategoryById(99L)
        );
    }

    // UPDATE

    @Test
    void updateCategory_shouldUpdateSuccessfully() {

        CategoryRequest updatedRequest =
                new CategoryRequest(
                        "Electronics & Gadgets",
                        "Updated description"
                );

        CategoryResponse updatedResponse =
                new CategoryResponse(
                        1L,
                        "Electronics & Gadgets",
                        "Updated description"
                );

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(categoryRepository.save(category))
                .thenReturn(category);

        when(categoryMapper.toResponse(category))
                .thenReturn(updatedResponse);

        CategoryResponse result =
                categoryService.updateCategory(1L, updatedRequest);

        assertEquals("Electronics & Gadgets", category.getName());
        assertEquals("Updated description", category.getDescription());
        assertEquals(updatedResponse, result);

        verify(categoryRepository).save(category);
    }

    @Test
    void updateCategory_shouldThrowWhenCategoryDoesNotExist() {

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                CategoryNotFoundException.class,
                () -> categoryService.updateCategory(99L, request)
        );

        verify(categoryRepository, never()).save(any());
    }

    // DELETE

    @Test
    void deleteCategory_shouldDeleteUnusedCategory() {

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productRepository.existsByCategory_Id(1L))
                .thenReturn(false);

        categoryService.deleteCategory(1L);

        verify(productRepository).existsByCategory_Id(1L);
        verify(categoryRepository).delete(category);
    }

    @Test
    void deleteCategory_shouldThrowWhenCategoryContainsProducts() {

        when(categoryRepository.findById(1L))
                .thenReturn(Optional.of(category));

        when(productRepository.existsByCategory_Id(1L))
                .thenReturn(true);

        assertThrows(
                CategoryInUseException.class,
                () -> categoryService.deleteCategory(1L)
        );

        verify(categoryRepository, never()).delete(any());
    }

    @Test
    void deleteCategory_shouldThrowWhenCategoryDoesNotExist() {

        when(categoryRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                CategoryNotFoundException.class,
                () -> categoryService.deleteCategory(99L)
        );

        verify(categoryRepository, never()).delete(any());
        verify(productRepository, never()).existsByCategory_Id(anyLong());
    }
}
