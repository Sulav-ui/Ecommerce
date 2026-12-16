package com.ecommerce.projection.report;

import java.math.BigDecimal;

public interface ProductStatisticsProjection {

    Long getTotalProducts();

    Long getActiveProducts();

    Long getInactiveProducts();

    Long getDeletedProducts();

    Long getProductsWithInventory();

    Long getProductsWithoutInventory();

    BigDecimal getAverageProductPrice();

    BigDecimal getMinimumProductPrice();

    BigDecimal getMaximumProductPrice();

}