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

import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.model.StripeObject;

@Service
public class StripeWebhookService {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    StripeWebhookService.class
            );

    private final PaymentGatewayService
            paymentGatewayService;

    private final WebhookTransactionService
            webhookTransactionService;

    private final PaymentTransactionService
            paymentTransactionService;

    private final RefundTransactionService
            refundTransactionService;

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final OrderCancellationService
            orderCancellationService;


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

        var deserializer =
                event.getDataObjectDeserializer();

        StripeObject stripeObject =
                deserializer.getObject()
                        .orElse(null);

        if (stripeObject instanceof PaymentIntent intent) {

            return intent.getId();
        }

        if (stripeObject instanceof Refund refund) {

            return refund.getId();
        }

        return null;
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

            Long id = Long.valueOf(
                    metadata.get(key)
            );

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

        // Retrieve current gateway state.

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

                if (paymentIntent.getLastPaymentError()
                        != null) {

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
                || !refund.getPaymentIntent().equals(
                        paymentIntent.getId())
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
        // This transaction must finish before cancellation
        // reconciliation starts.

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

        // Reconcile associated order cancellation, if present.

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

        // Manual review must remain under administrator control.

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

        // REQUESTED cancellations must enter PROCESSING
        // through the normal orchestration flow.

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

        // Confirm successful refund only when both gateway
        // and persisted refund states indicate success.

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

            // This method validates persisted refund success
            // and invokes cancellation finalization when eligible.

            result = orderCancellationService
                    .reconcileRefundSuccess(
                            cancellationId,
                            internalRefundId
                    );

        } else {

            // Pending or failed refunds must be handled
            // by the normal reconciliation workflow.

            result = orderCancellationService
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

        // Recover object ID if it was not available
        // during initial registration.

        if (gatewayObjectId == null
                || gatewayObjectId.isBlank()) {

            Event stripeEvent =
                    paymentGatewayService
                            .retrieveWebhookEvent(
                                    eventData.gatewayEventId()
                            );

            if (stripeEvent == null
                    || !eventData.gatewayEventId().equals(
                            stripeEvent.getId())
                    || !eventType.equals(
                            stripeEvent.getType())
                    || !Boolean.FALSE.equals(
                            stripeEvent.getLivemode())) {

                throw new PaymentProcessingException(
                        "Invalid retrieved webhook event"
                );
            }

            gatewayObjectId =
                    extractGatewayObjectId(
                            stripeEvent
                    );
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

            // Mark event as successfully processed.

            webhookTransactionService.markProcessed(

                    eventData.id(),

                    eventData.processingAttempts()
            );

            logger.info(
                    "Webhook event processed. Event ID: {}",
                    eventData.gatewayEventId()
            );

        } catch (Exception exception) {

            // Record sanitized failure information.

            webhookTransactionService.markFailed(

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

        // Extract Stripe object identifier.

        String gatewayObjectId =
                extractGatewayObjectId(
                        stripeEvent
                );

        // Register verified webhook.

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
            //
            // Retry registration in a new transaction.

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