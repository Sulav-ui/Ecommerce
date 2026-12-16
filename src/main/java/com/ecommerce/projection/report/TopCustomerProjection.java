package com.ecommerce.projection.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface TopCustomerProjection {

    Long getCustomerId();

    String getFirstName();

    String getLastName();

    String getEmail();

    Boolean getActive();

    Long getTotalPaidOrders();

    Long getDeliveredOrders();

    Long getTotalItemsPurchased();

    BigDecimal getTotalPaidAmount();

    BigDecimal getTotalRefundedAmount();

    LocalDateTime getFirstOrderDate();

    LocalDateTime getLastOrderDate();

}