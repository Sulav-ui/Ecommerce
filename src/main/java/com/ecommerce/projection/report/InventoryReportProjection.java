package com.ecommerce.projection.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface InventoryReportProjection {

    Long getInventoryId();

    Long getProductId();

    String getProductName();

    String getSku();

    String getCategoryName();

    Integer getTotalQuantity();

    Integer getReservedQuantity();

    Integer getAvailableQuantity();

    Integer getLowStockThreshold();

    String getStockStatus();

    BigDecimal getUnitSellingPrice();

    BigDecimal getTotalStockRetailValue();

    BigDecimal getAvailableStockRetailValue();

    Boolean getProductActive();

    Boolean getProductDeleted();

    LocalDateTime getUpdatedAt();

}