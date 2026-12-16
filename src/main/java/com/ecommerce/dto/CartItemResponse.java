package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartItemResponse {

    private Long id;

    private Long productId;

    private String productName;

    private String sku;

    private String imageUrl;

    // Pricing information
    private BigDecimal originalUnitPrice;

    private BigDecimal unitPrice;

    private BigDecimal discountPercentage;

    private BigDecimal discountAmount;

    private boolean discountEffective;

    private int quantity;

    private BigDecimal originalSubtotal;

    private BigDecimal subtotal;

    private BigDecimal totalSavings;

    // Inventory information
    private int availableQuantity;

    private boolean productAvailable;

    private boolean sufficientStock;

    // Audit information
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}