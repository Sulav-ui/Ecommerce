package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.InventoryStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WishlistItemResponse {

    // ==========================================
    // 1. WISHLIST INFORMATION
    // ==========================================

    private Long id;


    // ==========================================
    // 2. PRODUCT INFORMATION
    // ==========================================

    private Long productId;

    private String productName;

    private String sku;

    private String description;

    private String brand;

    private String imageUrl;

    private BigDecimal price;


    // ==========================================
    // 3. CATEGORY INFORMATION
    // ==========================================

    private Long categoryId;

    private String categoryName;


    // ==========================================
    // 4. PRODUCT AVAILABILITY
    // ==========================================

    private boolean productAvailable;

    private int availableQuantity;

    private InventoryStatus stockStatus;

    private boolean canAddToCart;


    // ==========================================
    // 5. TIMESTAMP
    // ==========================================

    private LocalDateTime createdAt;

}