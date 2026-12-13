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

    private BigDecimal totalAmount;

    private boolean checkoutEligible;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}