package com.ecommerce.projection.report;

import java.math.BigDecimal;

public interface CustomerPurchaseProjection {

    Long getPurchasingCustomers();

    Long getRepeatCustomers();

    Long getTotalPaidOrders();

    BigDecimal getTotalCustomerSpending();

}