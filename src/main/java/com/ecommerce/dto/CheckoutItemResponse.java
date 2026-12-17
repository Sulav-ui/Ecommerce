package com.ecommerce.dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutItemResponse {

    // Cart information

    private Long cartItemId;

    // Product information

    private Long productId;

    private String productName;

    private String sku;

    private String imageUrl;

    private Long categoryId;

    private String categoryName;

    // Quantity information

    private int quantity;

    private int availableQuantity;

    private int maximumAllowedQuantity;

    // Unit pricing

    private BigDecimal originalUnitPrice;

    private BigDecimal unitPrice;

    private BigDecimal discountPercentage;

    private BigDecimal discountAmount;

    // Total pricing

    private BigDecimal originalSubtotal;

    private BigDecimal subtotal;

    private BigDecimal totalSavings;

    // Availability information

    private boolean productAvailable;

    private boolean sufficientStock;

    private boolean quantityValid;

    private boolean priceValid;

    private boolean productDiscountApplied;

    private boolean lowStock;

    private boolean checkoutEligible;

    // Additional information

    private String availabilityMessage;
}