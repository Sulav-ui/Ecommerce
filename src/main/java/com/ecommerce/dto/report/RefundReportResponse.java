package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RefundReportResponse {

    private LocalDate startDate;

    private LocalDate endDate;

    private long totalRefundRequests;

    private long initiatedRefunds;

    private long pendingRefunds;

    private long successfulRefunds;

    private long failedRefunds;

    private long cancelledRefunds;

    private long fullyRefundedPayments;

    private long partiallyRefundedPayments;

    private BigDecimal totalRequestedAmount;

    private BigDecimal totalSuccessfulRefundAmount;

    private BigDecimal totalPendingRefundAmount;

    private BigDecimal totalFailedRefundAmount;

    private BigDecimal averageRefundAmount;

    private BigDecimal refundSuccessRate;

    private String currency;

}