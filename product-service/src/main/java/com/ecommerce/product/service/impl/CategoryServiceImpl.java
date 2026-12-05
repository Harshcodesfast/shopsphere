package com.ecommerce.product.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.product.dto.CategoryRequest;
import com.ecommerce.product.dto.CategoryResponse;
import com.ecommerce.product.entity.Category;
import com.ecommerce.product.exception.CategoryInUseException;
import com.ecommerce.product.exception.CategoryNotFoundException;
import com.ecommerce.product.exception.ProductNotFoundException;
import com.ecommerce.product.mapper.CategoryMapper;
import com.ecommerce.product.repository.CategoryRepository;
import com.ecommerce.product.repository.ProductRepository;
import com.ecommerce.product.service.CategoryService;

import lombok.RequiredArgsConstructor;

@Service
@Transactional
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

	private final CategoryRepository categoryRepository;
	private final CategoryMapper categoryMapper;
	private final ProductRepository productRepository;

	@Override
	public CategoryResponse addCategory(CategoryRequest request) {

		Category category = categoryMapper.toEntity(request);

		Category savedCategory = categoryRepository.save(category);

		return categoryMapper.toResponse(savedCategory);
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> getAllCategories() {

		return categoryRepository.findAll().stream().map(categoryMapper::toResponse).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryResponse getCategoryById(Long id) {

		Category category = categoryRepository.findById(id)
				.orElseThrow(() -> new CategoryNotFoundException("Category not found"));

		return categoryMapper.toResponse(category);
	}

	@Override
	public CategoryResponse updateCategory(Long id, CategoryRequest request) {

		Category category = categoryRepository.findById(id)
				.orElseThrow(() -> new CategoryNotFoundException("Category not found"));

		category.setName(request.name());
		category.setDescription(request.description());

		Category updatedCategory = categoryRepository.save(category);

		return categoryMapper.toResponse(updatedCategory);
	}

	@Override
	public void deleteCategory(Long id) {

		Category category = categoryRepository.findById(id)
				.orElseThrow(() -> new CategoryNotFoundException("Category not found"));

		if (productRepository.existsByCategory_Id(id)) {
			throw new CategoryInUseException("Cannot delete category containing products");
		}

		categoryRepository.delete(category);
	}
}