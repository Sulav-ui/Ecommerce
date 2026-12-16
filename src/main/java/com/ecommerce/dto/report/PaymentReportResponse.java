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
public class PaymentReportResponse {

    private LocalDate startDate;

    private LocalDate endDate;


    // Logical payment statistics

    private long totalPayments;

    private long initiatedPayments;

    private long successfulPayments;

    private long failedPayments;

    private long cancelledPayments;

    private long fullyRefundedPayments;


    // Payment transaction statistics

    private long totalTransactions;

    private long successfulTransactions;

    private long failedTransactions;

    private long cancelledTransactions;

    private long processingTransactions;

    private long requiresActionTransactions;


    // Financial statistics

    private BigDecimal totalPaidAmount;

    private BigDecimal totalRefundedAmount;

    private BigDecimal netCollections;

    private BigDecimal averagePaymentAmount;

    private BigDecimal paymentSuccessRate;

    private String currency;

}