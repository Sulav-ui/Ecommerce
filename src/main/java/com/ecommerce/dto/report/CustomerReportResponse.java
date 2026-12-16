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
public class CustomerReportResponse {

    private LocalDate startDate;

    private LocalDate endDate;

    private long totalCustomers;

    private long activeCustomers;

    private long inactiveCustomers;

    private long newCustomers;

    private long purchasingCustomers;

    private long repeatCustomers;

    private BigDecimal repeatCustomerRate;

    private BigDecimal averageCustomerOrderValue;

    private BigDecimal totalCustomerSpending;

    private String currency;

}