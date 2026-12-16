package com.ecommerce.projection.report;

public interface InventoryStatisticsProjection {

    Long getTotalInventoryRecords();

    Long getInStockProducts();

    Long getLowStockProducts();

    Long getOutOfStockProducts();

    Long getTotalStockQuantity();

    Long getReservedStockQuantity();

    Long getAvailableStockQuantity();

}