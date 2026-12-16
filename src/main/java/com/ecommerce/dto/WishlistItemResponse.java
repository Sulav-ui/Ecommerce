package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.InventoryStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WishlistItemResponse {

    private Long id;

    private Long productId;

    private String productName;

    private String sku;

    private String description;

    private String brand;

    private String imageUrl;

    // Pricing information
    private BigDecimal originalPrice;

    private BigDecimal price;

    private BigDecimal discountPercentage;

    private BigDecimal discountAmount;

    private boolean discountEffective;

    private String currency;

    // Category information
    private Long categoryId;

    private String categoryName;

    // Inventory information
    private boolean productAvailable;

    private int availableQuantity;

    private InventoryStatus stockStatus;

    private boolean canAddToCart;

    // Audit information
    private LocalDateTime createdAt;

}