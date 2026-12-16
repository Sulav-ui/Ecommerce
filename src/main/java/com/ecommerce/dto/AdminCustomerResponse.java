package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.Role;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminCustomerResponse {

    private Long id;

    private String firstName;

    private String lastName;

    private String fullName;

    private String email;

    private String phone;

    private Role role;

    private boolean active;

    private long totalOrders;

    private long deliveredOrders;

    private long cancelledOrders;

    private BigDecimal totalPaidAmount;

    private BigDecimal totalRefundedAmount;

    private BigDecimal netSpending;

    private String currency;

    private LocalDateTime lastOrderDate;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}