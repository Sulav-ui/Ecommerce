package com.ecommerce.projection.report;

import java.math.BigDecimal;

import com.ecommerce.enums.RefundStatus;

public interface RefundStatusProjection {

    RefundStatus getRefundStatus();

    Long getRefundCount();

    BigDecimal getTotalRefundAmount();

}