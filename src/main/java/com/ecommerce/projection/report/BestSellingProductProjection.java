package com.ecommerce.projection.report;

import java.math.BigDecimal;

public interface BestSellingProductProjection {

    Long getProductId();

    String getProductName();

    String getSku();

    String getImageUrl();

    Long getTotalQuantitySold();

    Long getTotalOrders();

    BigDecimal getGrossItemSales();

    Boolean getActive();

    Boolean getDeleted();

}