package com.ecommerce.projection.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface CustomerPurchaseStatisticsProjection {

    Long getCustomerId();

    Long getTotalOrders();

    Long getDeliveredOrders();

    Long getCancelledOrders();

    BigDecimal getTotalPaidAmount();

    BigDecimal getTotalRefundedAmount();

    LocalDateTime getLastOrderDate();

}