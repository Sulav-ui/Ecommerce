package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TopCustomerResponse {

    private Long customerId;

    private String firstName;

    private String lastName;

    private String email;

    private boolean active;

    private long totalPaidOrders;

    private long deliveredOrders;

    private long totalItemsPurchased;

    private BigDecimal totalPaidAmount;

    private BigDecimal totalRefundedAmount;

    private BigDecimal netSpending;

    private BigDecimal averageOrderValue;

    private LocalDateTime firstOrderDate;

    private LocalDateTime lastOrderDate;

    private String currency;

}