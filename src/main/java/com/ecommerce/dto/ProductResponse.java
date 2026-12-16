package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class ProductResponse {


    // ==========================================
    // 1. BASIC PRODUCT INFORMATION
    // ==========================================

    private Long id;


    private String name;


    private String sku;


    private String description;


    private String brand;


    // ==========================================
    // 2. PRODUCT PRICING
    // ==========================================

    private BigDecimal price;


    private ProductPricingResponse pricing;


    // ==========================================
    // 3. PRODUCT IMAGES
    // ==========================================

    private String imageUrl;


    private ProductImageResponse primaryImage;


    private List<ProductImageResponse> images =
            new ArrayList<>();


    // ==========================================
    // 4. PRODUCT CATEGORY
    // ==========================================

    private Long categoryId;


    private String categoryName;


    // ==========================================
    // 5. PRODUCT RATINGS
    // ==========================================

    private ProductRatingSummary rating;


    // ==========================================
    // 6. PRODUCT AVAILABILITY
    // ==========================================

    private ProductAvailabilityResponse availability;


    // ==========================================
    // 7. PRODUCT STATUS
    // ==========================================

    private boolean active;


    private boolean deleted;


    // ==========================================
    // 8. AUDIT FIELDS
    // ==========================================

    private LocalDateTime createdAt;


    private LocalDateTime updatedAt;


    private LocalDateTime deletedAt;

}