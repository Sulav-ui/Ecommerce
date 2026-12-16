package com.ecommerce.projection.report;

import java.math.BigDecimal;

import com.ecommerce.enums.CouponUsageStatus;

public interface CouponUsageProjection {

    CouponUsageStatus getUsageStatus();

    Long getUsageCount();

    Long getUniqueCustomers();

    Long getOrderCount();

    BigDecimal getTotalDiscountAmount();

}