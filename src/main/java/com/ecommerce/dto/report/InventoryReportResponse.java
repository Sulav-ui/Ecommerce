package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class InventoryReportResponse {

    private Long inventoryId;

    private Long productId;

    private String productName;

    private String sku;

    private String categoryName;

    private int totalQuantity;

    private int reservedQuantity;

    private int availableQuantity;

    private int lowStockThreshold;

    private String stockStatus;

    private BigDecimal unitSellingPrice;

    private BigDecimal totalStockRetailValue;

    private BigDecimal availableStockRetailValue;

    private boolean productActive;

    private boolean productDeleted;

    private String currency;

    private LocalDateTime updatedAt;

}