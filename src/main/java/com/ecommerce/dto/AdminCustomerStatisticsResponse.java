package com.ecommerce.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminCustomerStatisticsResponse {

    private long totalCustomers;

    private long activeCustomers;

    private long inactiveCustomers;

    private long newCustomersToday;

    private long newCustomersThisMonth;

    private long customersWithOrders;

    private long customersWithoutOrders;

    private LocalDateTime generatedAt;

}