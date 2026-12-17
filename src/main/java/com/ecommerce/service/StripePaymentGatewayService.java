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

    private final PaymentConfigurationService
            paymentConfigurationService;

    private static final String SUPPORTED_CURRENCY = "USD";

    private static final long MAX_REFUND_AMOUNT = 99999999L;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public StripePaymentGatewayService(
            StripeProperties stripeProperties,
            PaymentConfigurationService paymentConfigurationService) {

        this.stripeProperties = stripeProperties;

        this.paymentConfigurationService =
                paymentConfigurationService;
    }


    // ==========================================
    // 2. CHECK GATEWAY AVAILABILITY
    // ==========================================

    @Override
    public boolean isEnabled() {

        return stripeProperties.isEnabled()

                && paymentConfigurationService
                        .isPaymentGatewayEnabled()

                && !stripeProperties.isLiveMode();
    }


    private void validateGatewayEnabled() {

        if (stripeProperties.isLiveMode()) {

            throw new PaymentGatewayException(
                    "Stripe live mode is not supported");
        }

        if (!isEnabled()) {

            throw new PaymentGatewayException(
                    "Stripe payment gateway is disabled");
        }

        if (stripeProperties.getApi() == null

                || stripeProperties.getApi()
                        .getSecretKey() == null

                || stripeProperties.getApi()
                        .getSecretKey().isBlank()) {

            throw new PaymentGatewayException(
                    "Stripe secret key is not configured");
        }

        String secretKey =
                stripeProperties.getApi().getSecretKey();

        if (!secretKey.startsWith("sk_test_")) {

            throw new PaymentGatewayException(
                    "Stripe test-mode secret key is required");
        }
    }


    // ==========================================
    // 3. VALIDATE CURRENCY
    // ==========================================

    private String validateCurrency(String currency) {

        if (currency == null || currency.isBlank()) {

            throw new IllegalArgumentException(
                    "Currency is required");
        }

        String normalizedCurrency =
                currency.trim().toUpperCase(Locale.ROOT);

        // Validate the original payment currency.
        // Do not apply new checkout configuration.

        if (!SUPPORTED_CURRENCY.equals(normalizedCurrency)) {

            throw new IllegalArgumentException(
                    "Only USD currency is currently supported");
        }

        return normalizedCurrency.toLowerCase(Locale.ROOT);
    }


    // ==========================================
    // 4. CONVERT PAYMENT AMOUNT INTO CENTS
    // ==========================================

    private long convertAmountToMinorUnits(
            BigDecimal amount) {

        // Validate technical gateway limits.
        // Do not apply configurable checkout minimum
        // and maximum amounts to existing orders.

        paymentConfigurationService
                .validateGatewayAmount(amount);

        return paymentConfigurationService
                .convertToMinorUnits(amount);
    }


    // ==========================================
    // 5. VALIDATE IDEMPOTENCY KEY
    // ==========================================

    private void validateIdempotencyKey(
            String idempotencyKey) {

        if (idempotencyKey == null
                || idempotencyKey.isBlank()) {

            throw new IllegalArgumentException(
                    "Idempotency key is required");
        }

        if (idempotencyKey.length() > 255) {

            throw new IllegalArgumentException(
                    "Idempotency key exceeds maximum length");
        }

        if (!idempotencyKey.equals(
                idempotencyKey.trim())) {

            throw new IllegalArgumentException(
                    "Idempotency key contains surrounding whitespace");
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
                        stripeProperties.getApi().getSecretKey())

                .setIdempotencyKey(idempotencyKey)

                .build();
    }


    // ==========================================
    // 7. BUILD READ REQUEST OPTIONS
    // ==========================================

    private RequestOptions buildReadRequestOptions() {

        return RequestOptions.builder()

                .setApiKey(
                        stripeProperties.getApi().getSecretKey())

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

                || identifier.length() <= expectedPrefix.length()

                || !identifier.equals(identifier.trim())) {

            throw new IllegalArgumentException(
                    "Invalid gateway identifier");
        }
    }


    // ==========================================
    // 9. VALIDATE GATEWAY MODE
    // ==========================================

    private void validateGatewayMode(Boolean liveMode) {

        if (!Boolean.FALSE.equals(liveMode)) {

            throw new PaymentGatewayException(
                    "Unexpected Stripe gateway environment");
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

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate original payment currency.

        String normalizedCurrency =
                validateCurrency(currency);

        // 3. Validate and convert original payment amount.

        long amountInCents =
                convertAmountToMinorUnits(amount);

        // 4. Validate idempotency key.

        validateIdempotencyKey(idempotencyKey);

        // 5. Build Stripe payment intent parameters.

        PaymentIntentCreateParams.Builder paramsBuilder =
                PaymentIntentCreateParams.builder()

                        .setAmount(amountInCents)

                        .setCurrency(normalizedCurrency)

                        .addPaymentMethodType("card")

                        .setCaptureMethod(
                                PaymentIntentCreateParams
                                        .CaptureMethod.AUTOMATIC);

        // 6. Attach internal payment metadata.

        if (metadata != null && !metadata.isEmpty()) {

            paramsBuilder.putAllMetadata(metadata);
        }

        // 7. Create Stripe payment intent.

        try {

            PaymentIntent paymentIntent =
                    PaymentIntent.create(
                            paramsBuilder.build(),
                            buildRequestOptions(idempotencyKey));

            // 8. Validate gateway response.

            validatePaymentIntentResponse(paymentIntent);

            // 9. Validate returned payment amount.

            if (paymentIntent.getAmount() == null

                    || paymentIntent.getAmount()
                            != amountInCents) {

                throw new PaymentGatewayException(
                        "Stripe payment amount mismatch");
            }

            // 10. Validate returned currency.

            if (!normalizedCurrency.equalsIgnoreCase(
                    paymentIntent.getCurrency())) {

                throw new PaymentGatewayException(
                        "Stripe payment currency mismatch");
            }

            return paymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to create Stripe payment intent",
                    ex);
        }
    }


    // ==========================================
    // 11. RETRIEVE PAYMENT INTENT
    // ==========================================

    @Override
    public PaymentIntent retrievePaymentIntent(
            String paymentIntentId) {

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate payment intent identifier.

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_");

        // 3. Retrieve payment intent.

        try {

            PaymentIntent paymentIntent =
                    PaymentIntent.retrieve(
                            paymentIntentId,
                            buildReadRequestOptions());

            // 4. Validate gateway response.

            validatePaymentIntentResponse(paymentIntent);

            // 5. Validate returned identifier.

            if (!paymentIntentId.equals(
                    paymentIntent.getId())) {

                throw new PaymentGatewayException(
                        "Stripe payment identifier mismatch");
            }

            return paymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe payment intent",
                    ex);
        }
    }


    // ==========================================
    // 12. CANCEL PAYMENT INTENT
    // ==========================================

    @Override
    public PaymentIntent cancelPaymentIntent(
            String paymentIntentId,
            String idempotencyKey) {

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate gateway identifier.

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_");

        // 3. Validate idempotency key.

        validateIdempotencyKey(idempotencyKey);

        // 4. Retrieve current payment intent.

        PaymentIntent paymentIntent =
                retrievePaymentIntent(paymentIntentId);

        // 5. Return existing result if already cancelled.

        if ("canceled".equals(paymentIntent.getStatus())) {

            return paymentIntent;
        }

        // 6. Prevent cancellation of successful payments.

        if ("succeeded".equals(paymentIntent.getStatus())) {

            throw new PaymentGatewayException(
                    "Successful payments require refund processing");
        }

        // 7. Build cancellation parameters.

        PaymentIntentCancelParams params =
                PaymentIntentCancelParams.builder()
                        .build();

        // 8. Cancel Stripe payment intent.

        try {

            PaymentIntent cancelledPaymentIntent =
                    paymentIntent.cancel(
                            params,
                            buildRequestOptions(idempotencyKey));

            // 9. Validate gateway response.

            validatePaymentIntentResponse(
                    cancelledPaymentIntent);

            // 10. Validate returned identifier.

            if (!paymentIntentId.equals(
                    cancelledPaymentIntent.getId())) {

                throw new PaymentGatewayException(
                        "Cancelled payment identifier mismatch");
            }

            // 11. Validate cancellation status.

            if (!"canceled".equals(
                    cancelledPaymentIntent.getStatus())) {

                throw new PaymentGatewayException(
                        "Stripe payment cancellation is not confirmed");
            }

            return cancelledPaymentIntent;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to cancel Stripe payment intent",
                    ex);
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

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate payment intent identifier.

        validateGatewayIdentifier(
                paymentIntentId,
                "pi_");

        // 3. Validate original payment currency.

        String normalizedCurrency =
                validateCurrency(currency);

        // 4. Convert refund amount into cents.
        // Refunds may be smaller than the minimum
        // amount required to create a new payment.

        long amountInCents =
                convertRefundAmountToMinorUnits(amount);

        // 5. Validate idempotency key.

        validateIdempotencyKey(idempotencyKey);

        // 6. Retrieve original payment intent.

        PaymentIntent paymentIntent =
                retrievePaymentIntent(paymentIntentId);

        // 7. Validate payment status.

        if (!"succeeded".equals(
                paymentIntent.getStatus())) {

            throw new PaymentGatewayException(
                    "Only successful payments can be refunded");
        }

        // 8. Validate refund currency.

        if (!normalizedCurrency.equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new IllegalArgumentException(
                    "Refund currency does not match payment currency");
        }

        // 9. Validate refund against original received amount.

        if (paymentIntent.getAmountReceived() == null

                || paymentIntent.getAmountReceived() <= 0

                || amountInCents
                        > paymentIntent.getAmountReceived()) {

            throw new IllegalArgumentException(
                    "Refund amount exceeds original received amount");
        }

        // Remaining refundable balance is validated
        // by RefundTransactionService and Stripe.

        // 10. Build Stripe refund parameters.

        RefundCreateParams.Builder paramsBuilder =
                RefundCreateParams.builder()

                        .setPaymentIntent(paymentIntentId)

                        .setAmount(amountInCents);

        // 11. Attach refund metadata.

        if (metadata != null && !metadata.isEmpty()) {

            paramsBuilder.putAllMetadata(metadata);
        }

        // 12. Create refund.

        try {

            Refund refund = Refund.create(
                    paramsBuilder.build(),
                    buildRequestOptions(idempotencyKey));

            // 13. Validate gateway response.

            validateRefundResponse(refund);

            // 14. Validate original payment association.

            if (!paymentIntentId.equals(
                    refund.getPaymentIntent())) {

                throw new PaymentGatewayException(
                        "Stripe refund payment association mismatch");
            }

            // 15. Validate refund amount.

            if (refund.getAmount() == null

                    || refund.getAmount() != amountInCents) {

                throw new PaymentGatewayException(
                        "Stripe refund amount mismatch");
            }

            // 16. Validate refund currency.

            if (!normalizedCurrency.equalsIgnoreCase(
                    refund.getCurrency())) {

                throw new PaymentGatewayException(
                        "Stripe refund currency mismatch");
            }

            return refund;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to create Stripe refund",
                    ex);
        }
    }


    // ==========================================
    // 14. RETRIEVE REFUND
    // ==========================================

    @Override
    public Refund retrieveRefund(String refundId) {

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate refund identifier.

        validateGatewayIdentifier(
                refundId,
                "re_");

        // 3. Retrieve Stripe refund.

        try {

            Refund refund = Refund.retrieve(
                    refundId,
                    buildReadRequestOptions());

            // 4. Validate gateway response.

            validateRefundResponse(refund);

            // 5. Validate returned refund identifier.

            if (!refundId.equals(refund.getId())) {

                throw new PaymentGatewayException(
                        "Stripe refund identifier mismatch");
            }

            return refund;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe refund",
                    ex);
        }
    }


    // ==========================================
    // 15. VERIFY WEBHOOK SIGNATURE
    // ==========================================

    @Override
    public Event verifyWebhookSignature(
            String payload,
            String signatureHeader) {

        // Webhook verification must not depend on
        // current checkout or maintenance settings.

        validateGatewayEnabled();

        // 1. Validate webhook payload.

        if (payload == null || payload.isBlank()) {

            throw new InvalidWebhookSignatureException(
                    "Webhook payload is missing");
        }

        // 2. Validate signature header.

        if (signatureHeader == null
                || signatureHeader.isBlank()) {

            throw new InvalidWebhookSignatureException(
                    "Webhook signature is missing");
        }

        // 3. Retrieve webhook signing secret.

        String webhookSecret =
                stripeProperties.getWebhook() == null

                        ? null

                        : stripeProperties
                                .getWebhook()
                                .getSecret();

        // 4. Validate webhook signing secret.

        if (webhookSecret == null

                || webhookSecret.isBlank()

                || !webhookSecret.startsWith("whsec_")) {

            throw new PaymentGatewayException(
                    "Webhook signing secret is not configured correctly");
        }

        Event event;

        // 5. Verify Stripe signature.

        try {

            event = Webhook.constructEvent(
                    payload,
                    signatureHeader,
                    webhookSecret);

        } catch (SignatureVerificationException ex) {

            throw new InvalidWebhookSignatureException(
                    "Invalid Stripe webhook signature");

        } catch (JsonParseException ex) {

            throw new IllegalArgumentException(
                    "Invalid webhook payload",
                    ex);
        }

        // 6. Validate verified webhook event.

        validateWebhookEventResponse(event);

        return event;
    }


    // ==========================================
    // 16. RETRIEVE WEBHOOK EVENT
    // ==========================================

    @Override
    public Event retrieveWebhookEvent(String eventId) {

        // 1. Validate gateway availability.

        validateGatewayEnabled();

        // 2. Validate event identifier.

        validateGatewayIdentifier(
                eventId,
                "evt_");

        // 3. Retrieve original Stripe event.

        try {

            Event event = Event.retrieve(
                    eventId,
                    buildReadRequestOptions());

            // 4. Validate event response.

            validateWebhookEventResponse(event);

            // 5. Validate returned event identifier.

            if (!eventId.equals(event.getId())) {

                throw new PaymentGatewayException(
                        "Stripe webhook event identifier mismatch");
            }

            return event;

        } catch (StripeException ex) {

            throw new PaymentGatewayException(
                    "Unable to retrieve Stripe webhook event",
                    ex);
        }
    }


    // ==========================================
    // 17. CONVERT REFUND AMOUNT INTO CENTS
    // ==========================================

    private long convertRefundAmountToMinorUnits(
            BigDecimal amount) {

        // Refunds have a separate minimum amount.
        // A valid refund may be as small as $0.01.

        if (amount == null || amount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Refund amount must be greater than zero");
        }

        long amountInCents;

        try {

            amountInCents = amount

                    .movePointRight(2)

                    .longValueExact();

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    "Invalid refund monetary amount",
                    ex);
        }

        if (amountInCents <= 0) {

            throw new IllegalArgumentException(
                    "Minimum refund amount is $0.01");
        }

        if (amountInCents > MAX_REFUND_AMOUNT) {

            throw new IllegalArgumentException(
                    "Refund amount exceeds supported gateway limit");
        }

        return amountInCents;
    }


    // ==========================================
    // 18. VALIDATE PAYMENT INTENT RESPONSE
    // ==========================================

    private void validatePaymentIntentResponse(
            PaymentIntent paymentIntent) {

        if (paymentIntent == null) {

            throw new PaymentGatewayException(
                    "Stripe payment response is missing");
        }

        if (paymentIntent.getId() == null

                || paymentIntent.getId().isBlank()

                || !paymentIntent.getId().startsWith("pi_")) {

            throw new PaymentGatewayException(
                    "Invalid Stripe payment identifier");
        }

        // Validate test-mode environment.

        validateGatewayMode(
                paymentIntent.getLivemode());

        // Validate payment status.

        if (paymentIntent.getStatus() == null

                || paymentIntent.getStatus().isBlank()) {

            throw new PaymentGatewayException(
                    "Stripe payment status is missing");
        }

        // Validate payment amount.

        if (paymentIntent.getAmount() == null

                || paymentIntent.getAmount() <= 0) {

            throw new PaymentGatewayException(
                    "Stripe payment amount is invalid");
        }

        // Validate supported currency.

        if (!SUPPORTED_CURRENCY.equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new PaymentGatewayException(
                    "Unsupported Stripe payment currency");
        }
    }


    // ==========================================
    // 19. VALIDATE REFUND RESPONSE
    // ==========================================

    private void validateRefundResponse(Refund refund) {

        if (refund == null) {

            throw new PaymentGatewayException(
                    "Stripe refund response is missing");
        }

        if (refund.getId() == null

                || refund.getId().isBlank()

                || !refund.getId().startsWith("re_")) {

            throw new PaymentGatewayException(
                    "Invalid Stripe refund identifier");
        }

        // Validate refund amount.

        if (refund.getAmount() == null

                || refund.getAmount() <= 0) {

            throw new PaymentGatewayException(
                    "Stripe refund amount is invalid");
        }

        // Validate refund currency.

        if (!SUPPORTED_CURRENCY.equalsIgnoreCase(
                refund.getCurrency())) {

            throw new PaymentGatewayException(
                    "Unsupported Stripe refund currency");
        }

        // Validate refund status.

        if (refund.getStatus() == null

                || refund.getStatus().isBlank()) {

            throw new PaymentGatewayException(
                    "Stripe refund status is missing");
        }

        // Validate associated payment intent.

        if (refund.getPaymentIntent() == null

                || !refund.getPaymentIntent()
                        .startsWith("pi_")) {

            throw new PaymentGatewayException(
                    "Stripe refund payment association is missing");
        }

        // Validate the environment through the associated
        // payment intent rather than assuming Refund
        // exposes a livemode property.

        retrievePaymentIntent(
                refund.getPaymentIntent());
    }


    // ==========================================
    // 20. VALIDATE WEBHOOK EVENT RESPONSE
    // ==========================================

    private void validateWebhookEventResponse(Event event) {

        if (event == null) {

            throw new PaymentGatewayException(
                    "Stripe webhook event is missing");
        }

        if (event.getId() == null

                || event.getId().isBlank()

                || !event.getId().startsWith("evt_")) {

            throw new PaymentGatewayException(
                    "Invalid Stripe webhook event identifier");
        }

        // Validate test-mode environment.

        validateGatewayMode(event.getLivemode());

        // Validate event type.

        if (event.getType() == null

                || event.getType().isBlank()) {

            throw new PaymentGatewayException(
                    "Stripe webhook event type is missing");
        }
    }
}