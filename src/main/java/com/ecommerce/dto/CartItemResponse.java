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

    private BigDecimal unitPrice;

    private int quantity;

    private BigDecimal subtotal;

    private int availableQuantity;

    private boolean productAvailable;

    private boolean sufficientStock;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}