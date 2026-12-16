package com.ecommerce.projection.catalog;


public interface ProductInventoryProjection {


    Long getProductId();


    Integer getTotalQuantity();


    Integer getReservedQuantity();


    Integer getAvailableQuantity();


    Integer getLowStockThreshold();

}