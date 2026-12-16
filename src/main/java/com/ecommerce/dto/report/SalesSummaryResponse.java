package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import com.ecommerce.enums.ReportPeriod;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesSummaryResponse {

    private LocalDate startDate;

    private LocalDate endDate;

    private ReportPeriod reportPeriod;

    private long totalPaidOrders;

    private long totalItemsSold;

    private long totalSuccessfulPayments;

    private long totalSuccessfulRefunds;

    private BigDecimal grossSales;

    private BigDecimal totalDiscounts;

    private BigDecimal totalShippingCharges;

    private BigDecimal totalTax;

    private BigDecimal totalRefunds;

    private BigDecimal netCollections;

    private BigDecimal averageOrderValue;

    private String currency;

    private List<SalesReportResponse> salesBreakdown;

}