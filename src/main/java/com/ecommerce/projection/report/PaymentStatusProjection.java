package com.ecommerce.projection.report;

import java.math.BigDecimal;

import com.ecommerce.enums.PaymentStatus;

public interface PaymentStatusProjection {

    PaymentStatus getPaymentStatus();

    Long getPaymentCount();

    BigDecimal getTotalPaymentAmount();

    BigDecimal getTotalPaidAmount();

    BigDecimal getTotalRefundedAmount();

}