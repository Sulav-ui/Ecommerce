package com.ecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PaymentCancellationData;

import com.ecommerce.exception.PaymentGatewayException;
import com.ecommerce.exception.PaymentProcessingException;

import com.stripe.model.PaymentIntent;

@Service
public class PaymentCancellationService {

    private final PaymentGatewayService paymentGatewayService;

    private final PaymentTransactionService paymentTransactionService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentCancellationService(
            PaymentGatewayService paymentGatewayService,
            PaymentTransactionService paymentTransactionService) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.paymentTransactionService =
                paymentTransactionService;
    }


    // ==========================================
    // 2. VALIDATE GATEWAY
    // ==========================================

    private void validateGatewayAvailability() {

        if (!paymentGatewayService.isEnabled()) {

            throw new PaymentGatewayException(
                    "Payment gateway is currently disabled"
            );
        }
    }


    // ==========================================
    // 3. RECONCILE SUCCESSFUL PAYMENT
    // ==========================================

    private void reconcileSuccessfulPayment(
            PaymentCancellationData data,
            PaymentIntent paymentIntent) {

        paymentTransactionService
                .reconcileSuccessfulPayment(

                        data.orderId(),

                        data.paymentId(),

                        data.transactionId(),

                        paymentIntent
                );
    }


    // ==========================================
    // 4. RECONCILE CANCELLED PAYMENT
    // ==========================================

    private void reconcileCancelledPayment(
            PaymentCancellationData data,
            PaymentIntent paymentIntent) {

        paymentTransactionService
                .reconcileCancelledPayment(

                        data.orderId(),

                        data.paymentId(),

                        data.transactionId(),

                        paymentIntent
                );
    }


    // ==========================================
    // 5. PROCESS FINAL GATEWAY STATUS
    // ==========================================

    private boolean processGatewayStatus(
            PaymentCancellationData data,
            PaymentIntent paymentIntent) {

        if (paymentIntent == null
                || paymentIntent.getStatus() == null) {

            throw new PaymentProcessingException(
                    "Invalid gateway payment response"
            );
        }

        if (!data.gatewayPaymentIntentId().equals(
                paymentIntent.getId())
                || !Boolean.FALSE.equals(
                        paymentIntent.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid gateway payment association"
            );
        }

        switch (paymentIntent.getStatus()) {

            case "succeeded":

                reconcileSuccessfulPayment(
                        data,
                        paymentIntent
                );

                return false;

            case "canceled":

                reconcileCancelledPayment(
                        data,
                        paymentIntent
                );

                return true;

            default:

                return false;
        }
    }


    // ==========================================
    // 6. CANCEL PAYMENT
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    public boolean cancelPayment(Long orderId) {

        validateGatewayAvailability();

        // Transaction 1:
        // Prepare cancellation information

        PaymentCancellationData data =
                paymentTransactionService
                        .preparePaymentCancellation(orderId);

        // Retrieve current Stripe payment status

        PaymentIntent paymentIntent =
                paymentGatewayService
                        .retrievePaymentIntent(
                                data.gatewayPaymentIntentId()
                        );

        if (paymentIntent == null
                || paymentIntent.getStatus() == null
                || !data.gatewayPaymentIntentId().equals(
                        paymentIntent.getId())
                || !Boolean.FALSE.equals(
                        paymentIntent.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid gateway payment response"
            );
        }

        String gatewayStatus =
                paymentIntent.getStatus();

        // Already succeeded or cancelled

        if ("succeeded".equals(gatewayStatus)
                || "canceled".equals(gatewayStatus)) {

            return processGatewayStatus(
                    data,
                    paymentIntent
            );
        }

        // Wait for processing payments

        if ("processing".equals(gatewayStatus)) {

            return false;
        }

        // Validate cancellable gateway status

        switch (gatewayStatus) {

            case "requires_payment_method":

            case "requires_confirmation":

            case "requires_action":

            case "requires_capture":

                break;

            default:

                throw new PaymentProcessingException(
                        "Payment cannot currently be cancelled"
                );
        }

        // External Stripe cancellation request

        PaymentIntent cancelledIntent;

        try {

            cancelledIntent =
                    paymentGatewayService
                            .cancelPaymentIntent(

                                    data.gatewayPaymentIntentId(),

                                    data.cancellationIdempotencyKey()
                            );

        } catch (PaymentGatewayException exception) {

            // Payment may have changed while
            // cancellation was being requested

            PaymentIntent latestIntent =
                    paymentGatewayService
                            .retrievePaymentIntent(
                                    data.gatewayPaymentIntentId()
                            );

            if ("succeeded".equals(latestIntent.getStatus())
                    || "canceled".equals(
                            latestIntent.getStatus())) {

                return processGatewayStatus(
                        data,
                        latestIntent
                );
            }

            throw exception;
        }

        // Transaction 2:
        // Reconcile verified gateway outcome

        return processGatewayStatus(
                data,
                cancelledIntent
        );
    }

}