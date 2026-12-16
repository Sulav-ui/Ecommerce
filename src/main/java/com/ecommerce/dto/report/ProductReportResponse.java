package com.ecommerce.dto.report;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductReportResponse {

    private long totalProducts;

    private long activeProducts;

    private long inactiveProducts;

    private long deletedProducts;

    private long totalCategories;

    private long activeCategories;

    private long inactiveCategories;

    private long deletedCategories;

    private long productsWithInventory;

    private long productsWithoutInventory;

    private long inStockProducts;

    private long lowStockProducts;

    private long outOfStockProducts;

    private BigDecimal averageProductPrice;

    private BigDecimal minimumProductPrice;

    private BigDecimal maximumProductPrice;

    private String currency;

}