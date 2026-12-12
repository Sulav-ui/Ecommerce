package com.ecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import com.ecommerce.dto.CategoryRequest;
import com.ecommerce.dto.CategoryResponse;
import com.ecommerce.entity.Category;
import com.ecommerce.repository.CategoryRepository;
import com.ecommerce.exception.CategoryNotFoundException;
import com.ecommerce.exception.DuplicateCategoryException;
import java.util.List;
import java.time.LocalDateTime;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }
    
    private void mapRequestToEntity(
            CategoryRequest request, Category category) {

        category.setName(request.getName().trim());

        category.setDescription(
            request.getDescription() == null
                ? null
                : request.getDescription().trim()
        );
    }
    
    private CategoryResponse mapToResponse(Category category) {

        CategoryResponse response = new CategoryResponse();

        response.setId(category.getId());
        response.setName(category.getName());
        response.setDescription(category.getDescription());
        response.setActive(category.isActive());
        response.setDeleted(category.isDeleted());
        response.setCreatedAt(category.getCreatedAt());
        response.setUpdatedAt(category.getUpdatedAt());
        response.setDeletedAt(category.getDeletedAt());

        return response;
    }
    
    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {

        String name = request.getName().trim();

        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateCategoryException(
                    "Category name already exists");
        }

        Category category = new Category();

        mapRequestToEntity(request, category);

        category.setActive(true);
        category.setDeleted(false);

        try {

            Category savedCategory =
                    categoryRepository.saveAndFlush(category);

            return mapToResponse(savedCategory);

        } catch (DataIntegrityViolationException ex) {

            if (categoryRepository.existsByNameIgnoreCase(name)) {
                throw new DuplicateCategoryException(
                        "Category name already exists");
            }

            throw ex;
        }
    }
    
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {

        return categoryRepository.findByDeletedFalse()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
    
    private Category findCategoryOrThrow(Long id) {

        return categoryRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found"));
    }
    
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {

        Category category = findCategoryOrThrow(id);

        return mapToResponse(category);
    }
    
    
    @Transactional
    public CategoryResponse updateCategory(
            Long id, CategoryRequest request) {

        Category category = findCategoryForUpdate(id);

        String name = request.getName().trim();

        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateCategoryException(
                    "Category name already exists");
        }

        mapRequestToEntity(request, category);

        try {

            Category updatedCategory =
                    categoryRepository.saveAndFlush(category);

            return mapToResponse(updatedCategory);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateCategoryException(
                    "Category could not be updated due to a data constraint conflict");
        }
    }
    
    @Transactional
    public CategoryResponse activateCategory(Long id) {

        Category category = findCategoryForUpdate(id);

        if (category.isActive()) {
            return mapToResponse(category);
        }

        category.setActive(true);

        Category updatedCategory =
                categoryRepository.saveAndFlush(category);

        return mapToResponse(updatedCategory);
    }
    
    @Transactional
    public CategoryResponse deactivateCategory(Long id) {

        Category category = findCategoryForUpdate(id);

        if (!category.isActive()) {
            return mapToResponse(category);
        }

        category.setActive(false);

        Category updatedCategory =
                categoryRepository.saveAndFlush(category);

        return mapToResponse(updatedCategory);
    }
    
    @Transactional
    public void deleteCategory(Long id) {

        Category category = findCategoryForUpdate(id);

        category.setActive(false);
        category.setDeleted(true);
        category.setDeletedAt(LocalDateTime.now());

        categoryRepository.saveAndFlush(category);
    }
    
    @Transactional(readOnly = true)
    public List<CategoryResponse> getActiveCategories() {

        return categoryRepository
                .findByActiveTrueAndDeletedFalse()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }
    
    @Transactional(readOnly = true)
    public CategoryResponse getActiveCategoryById(Long id) {

        Category category = categoryRepository
                .findByIdAndActiveTrueAndDeletedFalse(id)
                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found"));

        return mapToResponse(category);
    }
    
    private Category findCategoryForUpdate(Long id) {

        return categoryRepository.findByIdAndDeletedFalseForUpdate(id)
                .orElseThrow(() ->
                    new CategoryNotFoundException("Category not found"));
    }

}