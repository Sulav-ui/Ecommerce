package com.ecommerce.dto;

public record PaymentCancellationData(

        Long orderId,

        Long paymentId,

        Long transactionId,

        String gatewayPaymentIntentId,

        String cancellationIdempotencyKey

) {
}