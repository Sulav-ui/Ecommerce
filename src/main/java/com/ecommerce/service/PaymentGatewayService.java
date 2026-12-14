package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.Map;

import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;

public interface PaymentGatewayService {

    // 1. Check whether payment gateway is enabled

    boolean isEnabled();


    // 2. Create a PaymentIntent

    PaymentIntent createPaymentIntent(
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            Map<String, String> metadata);


    // 3. Retrieve an existing PaymentIntent

    PaymentIntent retrievePaymentIntent(
            String paymentIntentId);


    // 4. Cancel an existing PaymentIntent

    PaymentIntent cancelPaymentIntent(
            String paymentIntentId,
            String idempotencyKey);


    // 5. Create a refund

    Refund createRefund(
            String paymentIntentId,
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            Map<String, String> metadata);


    // 6. Retrieve an existing refund

    Refund retrieveRefund(
            String refundId);


    // 7. Verify incoming webhook signature

    Event verifyWebhookSignature(
            String payload,
            String signatureHeader);


    // 8. Retrieve an existing webhook event

    Event retrieveWebhookEvent(
            String eventId);

}