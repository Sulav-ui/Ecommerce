package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.OrderCancellationStatus;

public record CustomerOrderCancellationResponse(

        Long cancellationId,

        String cancellationNumber,

        Long orderId,

        String orderNumber,

        OrderCancellationStatus cancellationStatus,

        BigDecimal originalPaidAmount,

        BigDecimal previouslyRefundedAmount,

        BigDecimal refundAmount,

        BigDecimal confirmedRefundAmount,

        String currency,

        boolean refundRequired,

        boolean refundConfirmed,

        boolean financiallyReconciled,

        LocalDateTime requestedAt,

        LocalDateTime refundConfirmedAt,

        LocalDateTime completedAt,

        String message

) {
}