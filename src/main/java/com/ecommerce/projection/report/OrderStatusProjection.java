package com.ecommerce.projection.report;

import java.math.BigDecimal;

import com.ecommerce.enums.OrderStatus;

public interface OrderStatusProjection {

    OrderStatus getOrderStatus();

    Long getOrderCount();

    BigDecimal getTotalOrderAmount();

}