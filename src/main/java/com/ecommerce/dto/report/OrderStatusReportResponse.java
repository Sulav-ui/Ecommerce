package com.ecommerce.dto.report;

import java.math.BigDecimal;

import com.ecommerce.enums.OrderStatus;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderStatusReportResponse {

    private OrderStatus orderStatus;

    private long orderCount;

    private BigDecimal totalOrderAmount;

    private BigDecimal percentage;

}