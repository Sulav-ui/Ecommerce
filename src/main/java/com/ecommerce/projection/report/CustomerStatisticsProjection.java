package com.ecommerce.projection.report;

public interface CustomerStatisticsProjection {

    Long getTotalCustomers();

    Long getActiveCustomers();

    Long getInactiveCustomers();

    Long getNewCustomers();

}