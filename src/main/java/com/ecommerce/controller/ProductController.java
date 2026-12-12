package com.ecommerce.controller;

import java.math.BigDecimal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.service.ProductService;
import com.ecommerce.util.ProductPagination;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {

        this.productService = productService;
    }

    // Browse, search and filter available products
    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>>
            getProducts(

            @RequestParam(name = "keyword", required = false)
            String keyword,

            @RequestParam(name = "categoryId", required = false)
            Long categoryId,

            @RequestParam(name = "brand", required = false)
            String brand,

            @RequestParam(name = "minPrice", required = false)
            BigDecimal minPrice,

            @RequestParam(name = "maxPrice", required = false)
            BigDecimal maxPrice,

            @RequestParam(name = "page", defaultValue = "0")
            int page,

            @RequestParam(name = "size", defaultValue = "10")
            int size,

            @RequestParam(name = "sortBy", defaultValue = "id")
            String sortBy,

            @RequestParam(name = "sortDirection", defaultValue = "desc")
            String sortDirection) {

        // Validate pagination and sorting
        Pageable pageable = ProductPagination.createPageable(
                page,
                size,
                sortBy,
                sortDirection
        );

        // Search and filter available products
        Page<ProductResponse> products =
                productService.searchProducts(
                        keyword,
                        categoryId,
                        brand,
                        minPrice,
                        maxPrice,
                        pageable
                );

        // Convert to standardized pagination response
        return ResponseEntity.ok(
                new PageResponse<>(products));
    }

    // Retrieve available product by ID
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProductById(
            @PathVariable("id") Long id) {

        return ResponseEntity.ok(
                productService.getActiveProductById(id));
    }
}