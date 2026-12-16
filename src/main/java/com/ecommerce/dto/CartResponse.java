package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CartResponse {

    private Long id;

    private List<CartItemResponse> items;

    private int totalItems;

    private long totalQuantity;

    // Pricing information
    private BigDecimal originalTotalAmount;

    private BigDecimal totalProductSavings;

    private BigDecimal totalAmount;

    private String currency;

    // Checkout eligibility
    private boolean checkoutEligible;

    // Audit information
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}