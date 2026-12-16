package com.ecommerce.controller;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.data.domain.Page;

import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.ProductResponse;
import com.ecommerce.dto.ProductFilterRequest;
import com.ecommerce.dto.ProductPricingResponse;
import com.ecommerce.dto.ProductImageResponse;

import com.ecommerce.service.ProductService;
import com.ecommerce.service.ProductImageService;


@RestController
@RequestMapping("/api/products")
public class ProductController {


    // ==========================================
    // 1. DEPENDENCIES
    // ==========================================

    private final ProductService productService;

    private final ProductImageService productImageService;


    // ==========================================
    // 2. CONSTRUCTOR
    // ==========================================

    public ProductController(

            ProductService productService,

            ProductImageService productImageService
    ) {

        this.productService = productService;

        this.productImageService = productImageService;
    }


    // ==========================================
    // 3. ADVANCED PRODUCT SEARCH AND FILTERING
    // ==========================================

    @GetMapping
    public ResponseEntity<PageResponse<ProductResponse>>
            getProducts(

            @RequestParam(
                    name = "keyword",
                    required = false
            )
            String keyword,

            @RequestParam(
                    name = "categoryId",
                    required = false
            )
            Long categoryId,

            @RequestParam(
                    name = "brand",
                    required = false
            )
            String brand,

            @RequestParam(
                    name = "minPrice",
                    required = false
            )
            BigDecimal minPrice,

            @RequestParam(
                    name = "maxPrice",
                    required = false
            )
            BigDecimal maxPrice,

            @RequestParam(
                    name = "minRating",
                    required = false
            )
            BigDecimal minRating,

            @RequestParam(
                    name = "inStock",
                    required = false
            )
            Boolean inStock,

            @RequestParam(
                    name = "lowStock",
                    required = false
            )
            Boolean lowStock,

            @RequestParam(
                    name = "discounted",
                    required = false
            )
            Boolean discounted,

            @RequestParam(
                    name = "minDiscountPercentage",
                    required = false
            )
            BigDecimal minDiscountPercentage,

            @RequestParam(
                    name = "page",
                    defaultValue = "0"
            )
            int page,

            @RequestParam(
                    name = "size",
                    defaultValue = "10"
            )
            int size,

            @RequestParam(
                    name = "sortBy",
                    defaultValue = "id"
            )
            String sortBy,

            @RequestParam(
                    name = "sortDirection",
                    defaultValue = "desc"
            )
            String sortDirection
    ) {

        ProductFilterRequest filter =
                new ProductFilterRequest();

        filter.setKeyword(keyword);

        filter.setCategoryId(categoryId);

        filter.setBrand(brand);

        filter.setMinPrice(minPrice);

        filter.setMaxPrice(maxPrice);

        filter.setMinRating(minRating);

        filter.setInStock(inStock);

        filter.setLowStock(lowStock);

        filter.setDiscounted(discounted);

        filter.setMinDiscountPercentage(
                minDiscountPercentage
        );

        filter.setPage(page);

        filter.setSize(size);

        filter.setSortBy(sortBy);

        filter.setSortDirection(sortDirection);

        Page<ProductResponse> products =
                productService.searchProducts(filter);

        return ResponseEntity.ok(

                new PageResponse<>(products)
        );
    }


    // ==========================================
    // 4. GET PRODUCT BY ID
    // ==========================================

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse>
            getProductById(

                    @PathVariable("id")
                    Long id
            ) {

        ProductResponse product =
                productService.getActiveProductById(id);

        return ResponseEntity.ok(product);
    }


    // ==========================================
    // 5. GET PRODUCT PRICING
    // ==========================================

    @GetMapping("/{id}/pricing")
    public ResponseEntity<ProductPricingResponse>
            getProductPricing(

                    @PathVariable("id")
                    Long id
            ) {

        ProductPricingResponse pricing =
                productService.getProductPricing(id);

        return ResponseEntity.ok(pricing);
    }


    // ==========================================
    // 6. GET AVAILABLE BRANDS
    // ==========================================

    @GetMapping("/brands")
    public ResponseEntity<List<String>>
            getAvailableBrands(

                    @RequestParam(
                            name = "categoryId",
                            required = false
                    )
                    Long categoryId
            ) {

        List<String> brands;

        if (categoryId == null) {

            brands =
                    productService.getAvailableBrands();

        } else {

            brands =
                    productService
                            .getAvailableBrandsByCategory(
                                    categoryId
                            );
        }

        return ResponseEntity.ok(brands);
    }


    // ==========================================
    // 7. GET PRODUCT IMAGE GALLERY
    // ==========================================

    @GetMapping("/{id}/images")
    public ResponseEntity<List<ProductImageResponse>>
            getProductImages(

                    @PathVariable("id")
                    Long id
            ) {

        List<ProductImageResponse> images =
                productImageService
                        .getPublicProductImages(id);

        return ResponseEntity.ok(images);
    }


    // ==========================================
    // 8. GET PRIMARY PRODUCT IMAGE
    // ==========================================

    @GetMapping("/{id}/images/primary")
    public ResponseEntity<ProductImageResponse>
            getPrimaryProductImage(

                    @PathVariable("id")
                    Long id
            ) {

        ProductImageResponse image =
                productImageService
                        .getPublicPrimaryImage(id);

        return ResponseEntity.ok(image);
    }

}