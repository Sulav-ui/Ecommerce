package com.ecommerce.event;

import java.math.BigDecimal;

import com.ecommerce.enums.NotificationType;

public record PaymentNotificationEvent(

        Long customerId,

        Long paymentId,

        Long transactionId,

        Long refundId,

        String orderNumber,

        BigDecimal amount,

        String currency,

        NotificationType notificationType

) {
}