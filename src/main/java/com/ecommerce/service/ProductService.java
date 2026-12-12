package com.ecommerce.service;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ProductRequest;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.entity.Product;
import com.ecommerce.entity.Category;
import com.ecommerce.repository.ProductRepository;
import com.ecommerce.repository.CategoryRepository;
import java.util.Locale;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import com.ecommerce.exception.CategoryNotFoundException;
import com.ecommerce.exception.DuplicateSkuException;
import com.ecommerce.exception.InactiveCategoryException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.ecommerce.exception.ProductNotFoundException;
import java.time.LocalDateTime;

import java.math.BigDecimal;

import org.springframework.data.jpa.domain.Specification;

import com.ecommerce.specification.ProductSpecification;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository) {

        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }
    
    private void mapRequestToEntity(
            ProductRequest request,
            Product product,
            Category category) {

        product.setName(request.getName().trim());

        product.setSku(
                request.getSku().trim()
                        .toUpperCase(java.util.Locale.ROOT)
        );

        product.setDescription(
                request.getDescription() == null
                        ? null
                        : request.getDescription().trim()
        );

        product.setPrice(request.getPrice());

        product.setBrand(
                request.getBrand() == null
                        ? null
                        : request.getBrand().trim()
        );

        product.setImageUrl(
                request.getImageUrl() == null
                        ? null
                        : request.getImageUrl().trim()
        );

        product.setCategory(category);
    }
    
    private ProductResponse mapToResponse(Product product) {

        ProductResponse response = new ProductResponse();

        response.setId(product.getId());

        response.setName(product.getName());

        response.setSku(product.getSku());

        response.setDescription(product.getDescription());

        response.setPrice(product.getPrice());

        response.setBrand(product.getBrand());

        response.setImageUrl(product.getImageUrl());

        response.setCategoryId(
                product.getCategory().getId()
        );

        response.setCategoryName(
                product.getCategory().getName()
        );

        response.setActive(product.isActive());

        response.setDeleted(product.isDeleted());

        response.setCreatedAt(product.getCreatedAt());

        response.setUpdatedAt(product.getUpdatedAt());

        response.setDeletedAt(product.getDeletedAt());

        return response;
    }
    
    private Category findActiveCategoryForUpdate(Long categoryId) {

        Category category = categoryRepository
                .findByIdAndDeletedFalseForUpdate(categoryId)
                .orElseThrow(() ->
                    new CategoryNotFoundException("Category not found"));

        if (!category.isActive()) {

            throw new InactiveCategoryException(
                    "Cannot assign product to an inactive category");
        }

        return category;
    }
    
    private String normalizeSku(String sku) {

        String normalizedSku = sku.trim()
                .toUpperCase(Locale.ROOT);

        if (normalizedSku.length() > 100) {

            throw new IllegalArgumentException(
                    "SKU must not exceed 100 characters");
        }

        return normalizedSku;
    }
    
    @Transactional
    public ProductResponse createProduct(ProductRequest request) {

        String sku = normalizeSku(request.getSku());

        // Check duplicate SKU
        if (productRepository.existsBySkuIgnoreCase(sku)) {

            throw new DuplicateSkuException(
                    "Product SKU already exists");
        }

        // Retrieve and validate category
        Category category =
                findActiveCategoryForUpdate(request.getCategoryId());

        // Create product entity
        Product product = new Product();

        // Map request fields
        mapRequestToEntity(request, product, category);

        // Set initial product status
        product.setActive(true);
        product.setDeleted(false);

        try {

            Product savedProduct =
                    productRepository.saveAndFlush(product);

            return mapToResponse(savedProduct);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateSkuException(
                    "Product could not be created due to a data constraint conflict");
        }
    }
    
    private Product findProductOrThrow(Long id) {

        return productRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() ->
                    new ProductNotFoundException("Product not found"));
    }
    
    private Product findProductForUpdate(Long id) {

        return productRepository
                .findByIdAndDeletedFalseForUpdate(id)
                .orElseThrow(() ->
                    new ProductNotFoundException("Product not found"));
    }
    
    @Transactional(readOnly = true)
    public Page<ProductResponse> getAllProducts(
            Pageable pageable) {

        return productRepository.findByDeletedFalse(pageable)
                .map(this::mapToResponse);
    }
    
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {

        Product product = findProductOrThrow(id);

        return mapToResponse(product);
    }
    
    @Transactional(readOnly = true)
    public Page<ProductResponse> getProductsByCategory(
            Long categoryId,
            Pageable pageable) {

        categoryRepository.findByIdAndDeletedFalse(categoryId)
                .orElseThrow(() ->
                    new CategoryNotFoundException("Category not found"));

        return productRepository
                .findByCategoryIdAndDeletedFalse(categoryId, pageable)
                .map(this::mapToResponse);
    }
    
    @Transactional
    public ProductResponse updateProduct(
            Long id, ProductRequest request) {

        // Retrieve and lock the existing product
        Product product = findProductForUpdate(id);

        // Normalize SKU
        String sku = normalizeSku(request.getSku());

        // Check whether another product uses the same SKU
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(sku, id)) {

            throw new DuplicateSkuException(
                    "Product SKU already exists");
        }

        // Retrieve and validate the requested category
        Category category =
                findActiveCategoryForUpdate(request.getCategoryId());

        // Update product fields
        mapRequestToEntity(request, product, category);

        try {

            Product updatedProduct =
                    productRepository.saveAndFlush(product);

            return mapToResponse(updatedProduct);

        } catch (DataIntegrityViolationException ex) {

            throw new DuplicateSkuException(
                    "Product could not be updated due to a data constraint conflict");
        }
    }
    
    @Transactional
    public ProductResponse activateProduct(Long id) {

        // Retrieve and lock the product
        Product product = findProductForUpdate(id);

        // Validate and lock the associated category
        findActiveCategoryForUpdate(
                product.getCategory().getId());

        // Check whether the product is already active
        if (product.isActive()) {

            return mapToResponse(product);
        }

        // Activate the product
        product.setActive(true);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }
    
    @Transactional
    public ProductResponse deactivateProduct(Long id) {

        // Retrieve and lock the product
        Product product = findProductForUpdate(id);

        // Check whether the product is already inactive
        if (!product.isActive()) {

            return mapToResponse(product);
        }

        // Deactivate the product
        product.setActive(false);

        Product updatedProduct =
                productRepository.saveAndFlush(product);

        return mapToResponse(updatedProduct);
    }
    
    @Transactional
    public void deleteProduct(Long id) {

        // Retrieve and lock the product
        Product product = findProductForUpdate(id);

        // Deactivate the product
        product.setActive(false);

        // Mark the product as deleted
        product.setDeleted(true);

        // Record deletion timestamp
        product.setDeletedAt(LocalDateTime.now());

        // Persist changes
        productRepository.saveAndFlush(product);
    }
    
    @Transactional(readOnly = true)
    public Page<ProductResponse> getActiveProducts(
            Pageable pageable) {

        return productRepository
                .findByActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                        pageable)
                .map(this::mapToResponse);
    }
    
    @Transactional(readOnly = true)
    public ProductResponse getActiveProductById(Long id) {

        Product product = productRepository
                .findByIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(id)
                .orElseThrow(() ->
                    new ProductNotFoundException("Product not found"));

        return mapToResponse(product);
    }
    
    @Transactional(readOnly = true)
    public Page<ProductResponse> getActiveProductsByCategory(
            Long categoryId,
            Pageable pageable) {

        // Validate category availability
        categoryRepository
                .findByIdAndActiveTrueAndDeletedFalse(categoryId)
                .orElseThrow(() ->
                    new CategoryNotFoundException("Category not found"));

        // Retrieve publicly available products
        return productRepository
                .findByCategoryIdAndActiveTrueAndDeletedFalseAndCategoryActiveTrueAndCategoryDeletedFalse(
                        categoryId, pageable)
                .map(this::mapToResponse);
    }
    
    private void validateSearchParameters(
            String keyword,
            Long categoryId,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice) {

        if (keyword != null && keyword.length() > 200) {

            throw new IllegalArgumentException(
                    "Keyword must not exceed 200 characters");
        }

        if (brand != null && brand.length() > 100) {

            throw new IllegalArgumentException(
                    "Brand must not exceed 100 characters");
        }

        if (categoryId != null && categoryId <= 0) {

            throw new IllegalArgumentException(
                    "Category ID must be positive");
        }

        if (minPrice != null && minPrice.signum() < 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot be negative");
        }

        if (maxPrice != null && maxPrice.signum() < 0) {

            throw new IllegalArgumentException(
                    "Maximum price cannot be negative");
        }

        if (minPrice != null && maxPrice != null
                && minPrice.compareTo(maxPrice) > 0) {

            throw new IllegalArgumentException(
                    "Minimum price cannot be greater than maximum price");
        }
    }
    
    
    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            String keyword,
            Long categoryId,
            String brand,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable) {

        // Validate search parameters
        validateSearchParameters(
                keyword,
                categoryId,
                brand,
                minPrice,
                maxPrice);

        // Validate category if provided
        if (categoryId != null) {

            categoryRepository
                    .findByIdAndActiveTrueAndDeletedFalse(categoryId)
                    .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found"));
        }

        // Combine all specifications
        Specification<Product> specification =
                ProductSpecification.isAvailable()

                .and(ProductSpecification.hasKeyword(keyword))

                .and(ProductSpecification.hasCategory(categoryId))

                .and(ProductSpecification.hasBrand(brand))

                .and(ProductSpecification.hasMinPrice(minPrice))

                .and(ProductSpecification.hasMaxPrice(maxPrice));

        // Execute dynamic query and map results
        return productRepository
                .findAll(specification, pageable)
                .map(this::mapToResponse);
    }
}