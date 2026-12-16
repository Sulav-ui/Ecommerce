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
public class BestSellingProductResponse {

    private Long productId;

    private String productName;

    private String sku;

    private String imageUrl;

    private long totalQuantitySold;

    private long totalOrders;

    private BigDecimal grossItemSales;

    private BigDecimal averageSellingPrice;

    private boolean active;

    private boolean deleted;

    private String currency;

}