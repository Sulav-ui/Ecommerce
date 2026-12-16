package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderReportResponse {

    private LocalDate startDate;

    private LocalDate endDate;

    private long totalOrders;

    private long pendingPaymentOrders;

    private long placedOrders;

    private long confirmedOrders;

    private long processingOrders;

    private long pendingOrders;

    private long shippedOrders;

    private long outForDeliveryOrders;

    private long deliveredOrders;

    private long cancelledOrders;

    private long paidOrders;

    private long refundedOrders;

    private BigDecimal totalOrderAmount;

    private BigDecimal averagePaidOrderValue;

    private BigDecimal deliveryRate;

    private BigDecimal cancellationRate;

    private String currency;

    private List<OrderStatusReportResponse> statusBreakdown;

}