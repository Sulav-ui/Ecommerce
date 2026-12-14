package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.ecommerce.config.StripeProperties;
import com.ecommerce.exception.InvalidWebhookSignatureException;
import com.ecommerce.exception.PaymentGatewayException;

import com.google.gson.JsonParseException;

import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.net.RequestOptions;
import com.stripe.net.Webhook;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.PaymentIntentCancelParams;
import com.stripe.param.RefundCreateParams;

@Service
public class StripePaymentGatewayService
        implements PaymentGatewayService {

    private final StripeProperties stripeProperties;

    private static final String SUPPORTED_CURRENCY = "USD";

    private static final long MIN_PAYMENT_AMOUNT = 50L;

    private static final long MAX_PAYMENT_AMOUNT = 99999999L;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public StripePaymentGatewayService(
            StripeProperties stripeProperties) {

        this.stripeProperties = stripeProperties;
    }


    // ==========================================
    // 2. CHECK GATEWAY AVAILABILITY
    // ==========================================

    @Override
    public boolean isEnabled() {

        return stripeProperties.isEnabled();
    }


    private void validateGatewayEnabled() {

        if (!isEnabled()) {

            throw new PaymentGatewayException(
                    "Stripe payment gateway is disabled"
            );
        }

        if (stripeProperties.isLiveMode()) {

            throw new PaymentGatewayException(
                    "Stripe live mode is not supported"
            );
        }
    }


    // ==========================================
    // 3. VALIDATE CURRENCY
    // ==========================================

    private String validateCurrency(String currency) {

        if (currency == null || currency.isBlank()) {

            throw new IllegalArgumentException(
                    "Currency is required"
            );
        }

        String normalizedCurrency =
                currency.trim().toUpperCase(Locale.ROOT);

        if (!SUPPORTED_CURRENCY.equals(normalizedCurrency)) {

            throw new IllegalArgumentException(
                    "Only USD currency is currently supported"
            );
        }

        return normalizedCurrency.toLowerCase(Locale.ROOT);
    }


    // ==========================================
    // 4. CONVERT AMOUNT INTO CENTS
    // ==========================================

    private long convertAmountToMinorUnits(
            BigDecimal amount) {

        if (amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalArgumentException(
                    "Amount must be greater than zero"
            );
        }

        long amountInCents;

        try {

            amountInCents = amount
                    .movePointRight(2)
                    .longValueExact();

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    "Invalid monetary amount",
                    ex
            );
        }

        if (amountInCents > MAX_PAYMENT_AMOUNT) {

            throw new IllegalArgumentException(
                    "Amount exceeds supported gateway limit"
            );
        }

        return amountInCents;
    }


    // ==========================================
    // 5. VALIDATE IDEMPOTENCY KEY
    // ==========================================

    private void validateIdempotencyKey(
            String idempotencyKey) {

        if (idempotencyKey == null
                || idempotencyKey.isBlank()) {

            throw new IllegalArgumentException(
                    "Idempotency key is required"
            );
        }

        if (idempotencyKey.length() > 255) {

            throw new IllegalArgumentException(
                    "Idempotency key exceeds maximum length"
            );
        }

        if (!idempotencyKey.equals(idempotencyKey.trim())) {

            throw new IllegalArgumentException(
                    "Idempotency key contains surrounding whitespace"
            );
        }
    }


    // ==========================================
    // 6. BUILD WRITE REQUEST OPTIONS
    // ==========================================

    private RequestOptions buildRequestOptions(
            String idempotencyKey) {

        validateIdempotencyKey(idempotencyKey);

        return RequestOptions.builder()
                .setApiKey(
                        stripeProperties.getApi().getSecretKey()
                )
                .setIdempotencyKey(idempotencyKey)
                .build();
    }


    // ==========================================
    // 7. BUILD READ REQUEST OPTIONS
    // ==========================================

    private RequestOptions buildReadRequestOptions() {

        return RequestOptions.builder()
                .setApiKey(
                        stripeProperties.getApi().getSecretKey()
                )
                .build();
    }


    // ==========================================
    // 8. VALIDATE GATEWAY IDENTIFIER
    // ==========================================

    private void validateGatewayIdentifier(
            String identifier,
            String expectedPrefix) {

        if (identifier == null
                || identifier.isBlank()
                || !identifier.startsWith(expectedPrefix)
                || !identifier.equals(identifier.trim())) {

            throw new IllegalArgumentException(
                    "Invalid gateway identifier"
            );
        }
    }


    // ==========================================
    // 9. VALIDATE GATEWAY MODE
    // ==========================================

    private void validateGatewayMode(Boolean liveMode) {

        if (!Boolean.FALSE.equals(liveMode)) {

            throw new PaymentGatewayException(
                    "Unexpected Stripe gateway environment"
            );
        }
    }


    // ==========================================
    // 10. CREATE PAYMENT INTENT
    // ==========================================

    @Override
    public PaymentIntent createPaymentIntent(
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            Map<String, String> metadata) {

        validateGatewayEnabled();

        String normalizedCurrency =
                validateCurrency(currency);

        long amountInCents =
                convertAmountToMinorUnits(amount);

        if (amountInCents < MIN_PAYMENT_AMOUNT) {

            throw new IllegalArgumentException(
                    "Minimum payment amount is $0.50"
            );
        }

        PaymentIntentCreateParams.Builder paramsBuilder =
                PaymentIntentCreateParams.builder()
                        .setAmount(amountInCents)
                        .setCurrency(normalizedCurrency)
                        .addPaymentMethodType("card")
                        .setCaptureMethod(
                                PaymentIntentCreateParams
                                        .CaptureMethod.AUTOMATIC
                        );

        if (metadata != null && !metadata.isEmpty()) {

            paramsBuilder.putAllMetadata(metadata);
        }

        try {

            PaymentIntent paymentIntent =
                    PaymentIntent.create(
                            paramsBuilder.build(),
                            buildRequestOptions(idempotencyKey)
                    );

            validateGatewayMode(
                    paymentIntent.getLivemode()
            );

            return paymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to create Stripe payment intent",
                    ex
            );
        }
    }


    // ==========================================
    // 11. RETRIEVE PAYMENT INTENT
    // ==========================================

    @Override
    public PaymentIntent retrievePaymentIntent(
            String paymentIntentId) {

        validateGatewayEnabled();

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_"
        );

        try {

            PaymentIntent paymentIntent =
                    PaymentIntent.retrieve(
                            paymentIntentId,
                            buildReadRequestOptions()
                    );

            validateGatewayMode(
                    paymentIntent.getLivemode()
            );

            return paymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe payment intent",
                    ex
            );
        }
    }


    // ==========================================
    // 12. CANCEL PAYMENT INTENT
    // ==========================================

    @Override
    public PaymentIntent cancelPaymentIntent(
            String paymentIntentId,
            String idempotencyKey) {

        validateGatewayEnabled();

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_"
        );

        validateIdempotencyKey(idempotencyKey);

        PaymentIntent paymentIntent =
                retrievePaymentIntent(paymentIntentId);

        // Return existing result if already cancelled

        if ("canceled".equals(paymentIntent.getStatus())) {

            return paymentIntent;
        }

        PaymentIntentCancelParams params =
                PaymentIntentCancelParams.builder()
                        .build();

        try {

            PaymentIntent cancelledPaymentIntent =
                    paymentIntent.cancel(
                            params,
                            buildRequestOptions(idempotencyKey)
                    );

            validateGatewayMode(
                    cancelledPaymentIntent.getLivemode()
            );

            return cancelledPaymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to cancel Stripe payment intent",
                    ex
            );
        }
    }


    // ==========================================
    // 13. CREATE REFUND
    // ==========================================

    @Override
    public Refund createRefund(
            String paymentIntentId,
            BigDecimal amount,
            String currency,
            String idempotencyKey,
            Map<String, String> metadata) {

        validateGatewayEnabled();

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_"
        );

        String normalizedCurrency =
                validateCurrency(currency);

        long amountInCents =
                convertAmountToMinorUnits(amount);

        validateIdempotencyKey(idempotencyKey);

        PaymentIntent paymentIntent =
                retrievePaymentIntent(paymentIntentId);

        if (!normalizedCurrency.equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new IllegalArgumentException(
                    "Refund currency does not match payment currency"
            );
        }

        RefundCreateParams.Builder paramsBuilder =
                RefundCreateParams.builder()
                        .setPaymentIntent(paymentIntentId)
                        .setAmount(amountInCents);

        if (metadata != null && !metadata.isEmpty()) {

            paramsBuilder.putAllMetadata(metadata);
        }

        try {

            return Refund.create(
                    paramsBuilder.build(),
                    buildRequestOptions(idempotencyKey)
            );

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to create Stripe refund",
                    ex
            );
        }
    }


    // ==========================================
    // 14. RETRIEVE REFUND
    // ==========================================

    @Override
    public Refund retrieveRefund(String refundId) {

        validateGatewayEnabled();

        validateGatewayIdentifier(
                refundId,
                "re_"
        );

        try {

            return Refund.retrieve(
                    refundId,
                    buildReadRequestOptions()
            );

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe refund",
                    ex
            );
        }
    }


    // ==========================================
    // 15. VERIFY WEBHOOK SIGNATURE
    // ==========================================

    @Override
    public Event verifyWebhookSignature(
            String payload,
            String signatureHeader) {

        validateGatewayEnabled();

        if (payload == null || payload.isBlank()) {

            throw new InvalidWebhookSignatureException(
                    "Webhook payload is missing"
            );
        }

        if (signatureHeader == null
                || signatureHeader.isBlank()) {

            throw new InvalidWebhookSignatureException(
                    "Webhook signature is missing"
            );
        }

        String webhookSecret =
                stripeProperties.getWebhook().getSecret();

        if (webhookSecret == null
                || webhookSecret.isBlank()) {

            throw new PaymentGatewayException(
                    "Webhook signing secret is not configured"
            );
        }

        Event event;

        try {

            event = Webhook.constructEvent(
                    payload,
                    signatureHeader,
                    webhookSecret
            );

        } catch (SignatureVerificationException ex) {

            throw new InvalidWebhookSignatureException(
                    "Invalid Stripe webhook signature"
            );

        } catch (JsonParseException ex) {

            throw new IllegalArgumentException(
                    "Invalid webhook payload",
                    ex
            );
        }

        validateGatewayMode(event.getLivemode());

        return event;
    }


    // ==========================================
    // 16. RETRIEVE WEBHOOK EVENT
    // ==========================================

    @Override
    public Event retrieveWebhookEvent(String eventId) {

        validateGatewayEnabled();

        validateGatewayIdentifier(
                eventId,
                "evt_"
        );

        try {

            Event event = Event.retrieve(
                    eventId,
                    buildReadRequestOptions()
            );

            validateGatewayMode(event.getLivemode());

            return event;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe webhook event",
                    ex
            );
        }
    }

}