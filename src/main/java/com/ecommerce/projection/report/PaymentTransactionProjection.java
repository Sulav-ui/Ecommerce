package com.ecommerce.projection.report;

import java.math.BigDecimal;

import com.ecommerce.enums.PaymentTransactionStatus;

public interface PaymentTransactionProjection {

    PaymentTransactionStatus getTransactionStatus();

    Long getTransactionCount();

    BigDecimal getTotalTransactionAmount();

}