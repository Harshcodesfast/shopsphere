
package com.ecommerce.product.controller;

import com.ecommerce.product.dto.CategoryRequest;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.exception.CategoryInUseException;
import com.ecommerce.product.exception.CategoryNotFoundException;
import com.ecommerce.product.exception.GlobalExceptionHandler;
import com.ecommerce.product.service.CategoryService;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CategoryController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void addCategory_shouldReturn201() throws Exception {
        CategoryRequest request = new CategoryRequest("Electronics", "Electronic items");
        CategoryResponse response = new CategoryResponse(1L, "Electronics", "Electronic items");

        when(categoryService.addCategory(any(CategoryRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Electronics"));
    }

    @Test
    void addCategory_shouldReturn400WhenNameIsBlank() throws Exception {
        String json = """
                {"name":" ","description":"Invalid category"}
                """;

        mockMvc.perform(post("/api/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(categoryService);
    }

    @Test
    void getAllCategories_shouldReturn200() throws Exception {
        when(categoryService.getAllCategories()).thenReturn(List.of(
                new CategoryResponse(1L, "Electronics", "Electronic items"),
                new CategoryResponse(2L, "Books", "Books and novels")
        ));

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Electronics"));
    }

    @Test
    void getCategoryById_shouldReturn200() throws Exception {
        when(categoryService.getCategoryById(1L))
                .thenReturn(new CategoryResponse(1L, "Electronics", "Electronic items"));

        mockMvc.perform(get("/api/categories/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Electronics"));
    }

    @Test
    void getCategoryById_shouldReturn404WhenNotFound() throws Exception {
        when(categoryService.getCategoryById(99L))
                .thenThrow(new CategoryNotFoundException("Category not found"));

        mockMvc.perform(get("/api/categories/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateCategory_shouldReturn200() throws Exception {
        CategoryRequest request = new CategoryRequest("Updated Electronics", "Updated description");
        CategoryResponse response = new CategoryResponse(1L, "Updated Electronics", "Updated description");

        when(categoryService.updateCategory(eq(1L), any(CategoryRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Electronics"));
    }

    @Test
    void updateCategory_shouldReturn400WhenNameIsBlank() throws Exception {
        String json = """
                {"name":"","description":"Invalid"}
                """;

        mockMvc.perform(put("/api/categories/1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(categoryService);
    }

    @Test
    void deleteCategory_shouldReturn204() throws Exception {
        doNothing().when(categoryService).deleteCategory(1L);

        mockMvc.perform(delete("/api/categories/1"))
                .andExpect(status().isNoContent());

        verify(categoryService).deleteCategory(1L);
    }

    @Test
    void deleteCategory_shouldReturn404WhenNotFound() throws Exception {
        doThrow(new CategoryNotFoundException("Category not found"))
                .when(categoryService).deleteCategory(99L);

        mockMvc.perform(delete("/api/categories/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteCategory_shouldReturn409WhenCategoryIsInUse() throws Exception {
        doThrow(new CategoryInUseException("Category is currently in use"))
                .when(categoryService).deleteCategory(1L);

        mockMvc.perform(delete("/api/categories/1"))
                .andExpect(status().isConflict());
    }

    @Test
    void addCategory_shouldReturn400ForMalformedJson() throws Exception {
        mockMvc.perform(post("/api/categories")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{invalid json}"))
                .andExpect(status().isBadRequest());
    }
}
