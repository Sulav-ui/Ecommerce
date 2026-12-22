package com.ecommerce.service;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.RefundPreparation;
import com.ecommerce.dto.PaymentRefundResponse;
import com.ecommerce.dto.WebhookEventData;

import com.ecommerce.entity.OrderCancellation;

import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.RefundStatus;

import com.ecommerce.exception.PaymentProcessingException;

import com.ecommerce.repository.OrderCancellationRepository;

import com.ecommerce.service.CancellationTransactionService
        .CancellationPreparation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonParseException;

import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;

@Service
public class StripeWebhookService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    StripeWebhookService.class
            );

    private final PaymentGatewayService paymentGatewayService;

    private final WebhookTransactionService webhookTransactionService;

    private final PaymentTransactionService paymentTransactionService;

    private final RefundTransactionService refundTransactionService;

    private final OrderCancellationRepository orderCancellationRepository;

    private final OrderCancellationService orderCancellationService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public StripeWebhookService(

            PaymentGatewayService paymentGatewayService,

            WebhookTransactionService webhookTransactionService,

            PaymentTransactionService paymentTransactionService,

            RefundTransactionService refundTransactionService,

            OrderCancellationRepository orderCancellationRepository,

            OrderCancellationService orderCancellationService) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.webhookTransactionService =
                webhookTransactionService;

        this.paymentTransactionService =
                paymentTransactionService;

        this.refundTransactionService =
                refundTransactionService;

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.orderCancellationService =
                orderCancellationService;
    }


    // ==========================================
    // 2. EXTRACT STRIPE OBJECT ID
    // ==========================================

    private String extractGatewayObjectId(Event event) {

        if (event == null
                || event.getType() == null
                || event.getData() == null) {

            return null;
        }

        String expectedObjectType;

        String expectedIdPrefix;

        if (event.getType().startsWith("payment_intent.")) {

            expectedObjectType = "payment_intent";

            expectedIdPrefix = "pi_";

        } else if (event.getType().startsWith("refund.")) {

            expectedObjectType = "refund";

            expectedIdPrefix = "re_";

        } else {

            return null;
        }

        // Extract only the object identifier.
        // Do not depend on version-specific Stripe deserialization.
        // The current gateway state is retrieved separately.

        try {

            String rawJson =
                    event.getDataObjectDeserializer()
                            .getRawJson();

            if (rawJson == null || rawJson.isBlank()) {

                return null;
            }

            JsonElement json =
                    JsonParser.parseString(rawJson);

            if (!json.isJsonObject()) {

                return null;
            }

            JsonObject object =
                    json.getAsJsonObject();

            JsonElement objectType =
                    object.get("object");

            JsonElement id =
                    object.get("id");

            if (objectType == null
                    || !objectType.isJsonPrimitive()
                    || !objectType.getAsJsonPrimitive().isString()
                    || id == null
                    || !id.isJsonPrimitive()
                    || !id.getAsJsonPrimitive().isString()) {

                return null;
            }

            String gatewayObjectId =
                    id.getAsString();

            if (!expectedObjectType.equals(
                    objectType.getAsString())
                    || !gatewayObjectId.startsWith(expectedIdPrefix)
                    || gatewayObjectId.length()
                            <= expectedIdPrefix.length()) {

                return null;
            }

            return gatewayObjectId;

        } catch (JsonParseException exception) {

            logger.warn(
                    "Unable to extract webhook object ID. Event ID: {}",
                    event.getId()
            );

            return null;
        }
    }


    // ==========================================
    // 3. EXTRACT INTERNAL RECORD ID
    // ==========================================

    private Long extractMetadataId(

            Map<String, String> metadata,

            String key) {

        if (metadata == null
                || metadata.get(key) == null) {

            throw new PaymentProcessingException(
                    "Required gateway metadata is missing"
            );
        }

        try {

            Long id =
                    Long.valueOf(metadata.get(key));

            if (id <= 0) {

                throw new NumberFormatException();
            }

            return id;

        } catch (NumberFormatException exception) {

            throw new PaymentProcessingException(
                    "Invalid gateway metadata identifier"
            );
        }
    }


    // ==========================================
    // 4. HANDLE PAYMENT INTENT EVENT
    // ==========================================

    private void processPaymentIntent(
            String paymentIntentId) {

        // Retrieve authoritative Stripe payment state.

        PaymentIntent paymentIntent =
                paymentGatewayService
                        .retrievePaymentIntent(
                                paymentIntentId
                        );

        if (paymentIntent == null
                || paymentIntent.getStatus() == null
                || !paymentIntentId.equals(
                        paymentIntent.getId())
                || !Boolean.FALSE.equals(
                        paymentIntent.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid gateway payment response"
            );
        }

        Map<String, String> metadata =
                paymentIntent.getMetadata();

        Long orderId =
                extractMetadataId(
                        metadata,
                        "orderId"
                );

        Long paymentId =
                extractMetadataId(
                        metadata,
                        "paymentId"
                );

        Long transactionId =
                extractMetadataId(
                        metadata,
                        "transactionId"
                );

        // Route according to current Stripe status.

        switch (paymentIntent.getStatus()) {

            case "succeeded":

                paymentTransactionService
                        .reconcileSuccessfulPayment(

                                orderId,

                                paymentId,

                                transactionId,

                                paymentIntent
                        );

                break;

            case "requires_payment_method":

                if (paymentIntent.getLastPaymentError() != null) {

                    paymentTransactionService
                            .reconcileFailedPayment(

                                    orderId,

                                    paymentId,

                                    transactionId,

                                    paymentIntent
                            );
                }

                break;

            case "canceled":

                paymentTransactionService
                        .reconcileCancelledPayment(

                                orderId,

                                paymentId,

                                transactionId,

                                paymentIntent
                        );

                break;

            case "processing":
            case "requires_action":
            case "requires_confirmation":
            case "requires_capture":

                // Non-terminal payment.
                // Keep inventory reserved.

                logger.info(
                        "Payment remains unresolved for order ID: {}",
                        orderId
                );

                break;

            default:

                throw new PaymentProcessingException(
                        "Unsupported gateway payment status"
                );
        }
    }


    // ==========================================
    // 5. HANDLE REFUND EVENT
    // ==========================================

    private void processRefund(
            String refundId) {

        // Retrieve current Stripe refund.

        Refund refund =
                paymentGatewayService
                        .retrieveRefund(refundId);

        if (refund == null
                || refund.getStatus() == null
                || !refundId.equals(refund.getId())
                || refund.getPaymentIntent() == null) {

            throw new PaymentProcessingException(
                    "Invalid gateway refund response"
            );
        }

        // Verify associated payment environment.

        PaymentIntent paymentIntent =
                paymentGatewayService
                        .retrievePaymentIntent(
                                refund.getPaymentIntent()
                        );

        if (paymentIntent == null
                || !Boolean.FALSE.equals(
                        paymentIntent.getLivemode())
                || !refund.getPaymentIntent()
                        .equals(paymentIntent.getId())
                || !"succeeded".equals(
                        paymentIntent.getStatus())) {

            throw new PaymentProcessingException(
                    "Invalid refund payment association"
            );
        }

        // Extract internal refund ID.

        Long internalRefundId =
                extractMetadataId(

                        refund.getMetadata(),

                        "refundId"
                );

        // Retrieve persisted refund preparation.

        RefundPreparation preparation =
                refundTransactionService
                        .getRefundPreparation(
                                internalRefundId
                        );

        // Reconcile refund and payment balance.
        // Complete this transaction before cancellation processing.

        PaymentRefundResponse refundResponse =
                refundTransactionService
                        .completeRefundInitiation(

                                preparation,

                                refund
                        );

        if (refundResponse == null
                || refundResponse.getRefundStatus() == null) {

            throw new PaymentProcessingException(
                    "Persisted refund response is unavailable"
            );
        }

        // Reconcile associated cancellation if present.

        reconcileAssociatedCancellation(

                internalRefundId,

                refundResponse.getRefundStatus(),

                refund.getStatus()
        );
    }


    // ==========================================
    // 6. RECONCILE ASSOCIATED ORDER CANCELLATION
    // ==========================================

    private void reconcileAssociatedCancellation(

            Long internalRefundId,

            RefundStatus refundStatus,

            String gatewayRefundStatus) {

        // Find cancellation using the persisted association.

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByPaymentRefundId(
                                internalRefundId
                        )
                        .orElse(null);

        // Ordinary refunds do not require cancellation processing.

        if (cancellation == null) {

            logger.debug(
                    "Refund is not associated with an order cancellation. "
                            + "Refund ID: {}",
                    internalRefundId
            );

            return;
        }

        Long cancellationId =
                cancellation.getId();

        // Prevent duplicate finalization.

        if (cancellation.isCompleted()
                || cancellation.isRejected()) {

            logger.debug(
                    "Ignoring terminal cancellation refund event. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        // Preserve administrator-controlled manual review.

        if (cancellation.isManualReviewRequired()) {

            logger.warn(
                    "Cancellation requires manual review. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        // Failed cancellations must follow controlled retry.

        if (cancellation.getCancellationStatus()
                == OrderCancellationStatus.FAILED) {

            logger.debug(
                    "Cancellation requires controlled retry. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        // Requested cancellations must enter processing first.

        if (cancellation.getCancellationStatus()
                == OrderCancellationStatus.REQUESTED) {

            logger.warn(
                    "Cancellation has not entered processing. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        CancellationPreparation result;

        // Confirm refund only when both persisted and
        // gateway refund states indicate success.

        if (refundStatus == RefundStatus.SUCCESS) {

            if (!"succeeded".equals(gatewayRefundStatus)) {

                throw new PaymentProcessingException(
                        "Gateway and persisted refund status mismatch"
                );
            }

            logger.info(
                    "Verified cancellation refund success. "
                            + "Cancellation ID: {}, Refund ID: {}",
                    cancellationId,
                    internalRefundId
            );

            result =
                    orderCancellationService
                            .reconcileRefundSuccess(

                                    cancellationId,

                                    internalRefundId
                            );

        } else {

            // Pending or failed refunds follow normal reconciliation.

            result =
                    orderCancellationService
                            .reconcileCancellationRefund(
                                    cancellationId
                            );
        }

        logCancellationResult(

                result,

                internalRefundId
        );
    }


    // ==========================================
    // 7. LOG CANCELLATION RECONCILIATION RESULT
    // ==========================================

    private void logCancellationResult(

            CancellationPreparation result,

            Long refundId) {

        if (result == null) {

            throw new PaymentProcessingException(
                    "Cancellation reconciliation result is missing"
            );
        }

        if (result.manualReviewRequired()) {

            logger.warn(
                    "Cancellation refund requires manual review. "
                            + "Cancellation ID: {}, Refund ID: {}",
                    result.cancellationId(),
                    refundId
            );

            return;
        }

        logger.info(
                "Cancellation refund reconciliation finished. "
                        + "Cancellation ID: {}, "
                        + "Refund ID: {}, "
                        + "Status: {}, "
                        + "Financially reconciled: {}",

                result.cancellationId(),

                refundId,

                result.cancellationStatus(),

                result.financiallyReconciled()
        );
    }


    // ==========================================
    // 8. ROUTE WEBHOOK EVENT
    // ==========================================

    private void routeWebhookEvent(
            WebhookEventData eventData) {

        String eventType =
                eventData.eventType();

        String gatewayObjectId =
                eventData.gatewayObjectId();

        // Recover object ID if unavailable during registration.

        if (gatewayObjectId == null
                || gatewayObjectId.isBlank()) {

            Event stripeEvent =
                    paymentGatewayService
                            .retrieveWebhookEvent(
                                    eventData.gatewayEventId()
                            );

            if (stripeEvent == null
                    || !eventData.gatewayEventId()
                            .equals(stripeEvent.getId())
                    || !eventType.equals(
                            stripeEvent.getType())
                    || !Boolean.FALSE.equals(
                            stripeEvent.getLivemode())) {

                throw new PaymentProcessingException(
                        "Invalid retrieved webhook event"
                );
            }

            gatewayObjectId =
                    extractGatewayObjectId(stripeEvent);
        }

        if (gatewayObjectId == null
                || gatewayObjectId.isBlank()) {

            throw new PaymentProcessingException(
                    "Webhook gateway object ID is missing"
            );
        }

        switch (eventType) {

            case "payment_intent.succeeded":
            case "payment_intent.payment_failed":
            case "payment_intent.canceled":
            case "payment_intent.processing":

                processPaymentIntent(
                        gatewayObjectId
                );

                break;

            case "refund.created":
            case "refund.updated":
            case "refund.failed":

                processRefund(
                        gatewayObjectId
                );

                break;

            default:

                throw new PaymentProcessingException(
                        "Unsupported webhook event type"
                );
        }
    }


    // ==========================================
    // 9. PROCESS REGISTERED WEBHOOK
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    public void processRegisteredEvent(
            Long eventId) {

        // Claim event in a separate transaction.

        var claimedEvent =
                webhookTransactionService
                        .claimEvent(eventId);

        if (claimedEvent.isEmpty()) {

            return;
        }

        WebhookEventData eventData =
                claimedEvent.get();

        try {

            // Retrieve gateway state and reconcile.

            routeWebhookEvent(eventData);

            // Mark successfully processed.

            webhookTransactionService
                    .markProcessed(

                            eventData.id(),

                            eventData.processingAttempts()
                    );

            logger.info(
                    "Webhook event processed. Event ID: {}",
                    eventData.gatewayEventId()
            );

        } catch (Exception exception) {

            // Record sanitized failure information.

            webhookTransactionService
                    .markFailed(

                            eventData.id(),

                            eventData.processingAttempts(),

                            exception.getClass().getSimpleName()
                    );

            logger.warn(
                    "Webhook processing failed. "
                            + "Event ID: {}, Error type: {}",

                    eventData.gatewayEventId(),

                    exception.getClass().getSimpleName()
            );
        }
    }


    // ==========================================
    // 10. RECEIVE STRIPE WEBHOOK
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    public void receiveWebhook(

            String payload,

            String signatureHeader) {

        // Verify Stripe signature before processing.

        Event stripeEvent =
                paymentGatewayService
                        .verifyWebhookSignature(

                                payload,

                                signatureHeader
                        );

        // Extract object identifier without relying on full
        // Stripe API version-specific deserialization.

        String gatewayObjectId =
                extractGatewayObjectId(stripeEvent);

        // Register the verified webhook event.

        Long eventId;

        try {

            eventId =
                    webhookTransactionService
                            .registerEvent(

                                    stripeEvent,

                                    gatewayObjectId
                            );

        } catch (DataIntegrityViolationException exception) {

            // A concurrent request may have registered
            // the same Stripe event.

            eventId =
                    webhookTransactionService
                            .registerEvent(

                                    stripeEvent,

                                    gatewayObjectId
                            );
        }

        // Process registered event.

        processRegisteredEvent(eventId);
    }

}