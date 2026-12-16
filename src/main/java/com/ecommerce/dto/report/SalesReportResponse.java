package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.ecommerce.enums.ReportPeriod;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesReportResponse {

    private ReportPeriod reportPeriod;

    private String periodLabel;

    private LocalDate periodStart;

    private LocalDate periodEnd;

    private long paidOrders;

    private long totalItemsSold;

    private long successfulPayments;

    private long successfulRefunds;

    private BigDecimal grossSales;

    private BigDecimal totalDiscounts;

    private BigDecimal totalShippingCharges;

    private BigDecimal totalTax;

    private BigDecimal totalRefunds;

    private BigDecimal netCollections;

    private BigDecimal averageOrderValue;

    private String currency;

}