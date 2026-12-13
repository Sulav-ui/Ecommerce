package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.InventoryStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InventoryResponse {

    private Long id;

    private Long productId;

    private String productName;

    private String sku;

    private int totalQuantity;

    private int reservedQuantity;

    private int availableQuantity;

    private int lowStockThreshold;

    private InventoryStatus stockStatus;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}