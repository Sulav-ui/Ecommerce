package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RefundPreparation(

        Long orderId,

        Long paymentId,

        Long transactionId,

        Long refundId,

        String refundNumber,

        String gatewayPaymentIntentId,

        String gatewayRefundId,

        String idempotencyKey,

        BigDecimal amount,

        String currency,

        LocalDateTime createdAt

) {
}