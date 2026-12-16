package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderItemResponse {

    // ==========================================
    // 1. PRODUCT INFORMATION
    // ==========================================

    private Long id;

    private Long productId;

    private String productName;

    private String sku;

    private String imageUrl;


    // ==========================================
    // 2. HISTORICAL PRICING INFORMATION
    // ==========================================

    private BigDecimal originalUnitPrice;

    private BigDecimal unitPrice;

    private BigDecimal discountPercentage;

    private BigDecimal discountAmount;

    private boolean productDiscountApplied;

    private int quantity;

    private BigDecimal originalSubtotal;

    private BigDecimal subtotal;

    private BigDecimal totalSavings;


    // ==========================================
    // 3. AUDIT INFORMATION
    // ==========================================

    private LocalDateTime createdAt;

}