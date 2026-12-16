package com.ecommerce.projection.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface SalesReportProjection {

    LocalDate getSalesDate();

    Long getPaidOrders();

    Long getTotalItemsSold();

    Long getSuccessfulPayments();

    BigDecimal getGrossSales();

    BigDecimal getTotalDiscounts();

    BigDecimal getTotalShippingCharges();

    BigDecimal getTotalTax();

}