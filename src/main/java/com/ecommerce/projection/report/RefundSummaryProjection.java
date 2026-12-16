package com.ecommerce.projection.report;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface RefundSummaryProjection {

    LocalDate getRefundDate();

    Long getSuccessfulRefunds();

    BigDecimal getTotalRefunds();

}