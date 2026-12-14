package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PaymentInitiationRequest;
import com.ecommerce.dto.PaymentInitiationResponse;

import com.ecommerce.exception.PaymentGatewayException;
import com.ecommerce.exception.PaymentProcessingException;

import com.ecommerce.service.PaymentTransactionService.PaymentPreparation;

import com.stripe.model.PaymentIntent;

@Service
public class PaymentService {

    private final PaymentGatewayService paymentGatewayService;

    private final PaymentTransactionService paymentTransactionService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentService(
            PaymentGatewayService paymentGatewayService,
            PaymentTransactionService paymentTransactionService) {

        this.paymentGatewayService = paymentGatewayService;

        this.paymentTransactionService =
                paymentTransactionService;
    }


    // ==========================================
    // 2. VALIDATE GATEWAY AVAILABILITY
    // ==========================================

    private void validateGatewayAvailability() {

        if (!paymentGatewayService.isEnabled()) {

            throw new PaymentGatewayException(
                    "Payment gateway is currently disabled"
            );
        }
    }


    // ==========================================
    // 3. VALIDATE PAYMENT REQUEST
    // ==========================================

    private void validatePaymentRequest(
            PaymentInitiationRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Payment request is required"
            );
        }

        if (request.getOrderId() == null
                || request.getOrderId() <= 0) {

            throw new IllegalArgumentException(
                    "Valid order ID is required"
            );
        }
    }


    // ==========================================
    // 4. BUILD STRIPE METADATA
    // ==========================================

    private Map<String, String> buildPaymentMetadata(
            PaymentPreparation preparation) {

        return Map.of(

                "orderId",
                preparation.orderId().toString(),

                "orderNumber",
                preparation.orderNumber(),

                "paymentId",
                preparation.paymentId().toString(),

                "paymentNumber",
                preparation.paymentNumber(),

                "transactionId",
                preparation.transactionId().toString(),

                "transactionNumber",
                preparation.transactionNumber()
        );
    }


    // ==========================================
    // 5. VALIDATE IDEMPOTENCY RETRY WINDOW
    // ==========================================

    private void validateRetryWindow(
            PaymentPreparation preparation) {

        LocalDateTime createdAt =
                preparation.transactionCreatedAt();

        if (createdAt == null
                || !createdAt.plusHours(23)
                        .isAfter(LocalDateTime.now())) {

            throw new PaymentProcessingException(
                    "Payment attempt requires reconciliation "
                    + "before it can be retried"
            );
        }
    }


    // ==========================================
    // 6. CREATE OR RETRIEVE PAYMENT INTENT
    // ==========================================

    private PaymentIntent createOrRetrievePaymentIntent(
            PaymentPreparation preparation) {

        String existingPaymentIntentId =
                preparation.gatewayPaymentIntentId();

        // Retrieve an existing PaymentIntent

        if (existingPaymentIntentId != null
                && !existingPaymentIntentId.isBlank()) {

            return paymentGatewayService
                    .retrievePaymentIntent(
                            existingPaymentIntentId
                    );
        }

        // Prevent unsafe retries of old requests

        validateRetryWindow(preparation);

        // Create a new PaymentIntent using
        // the previously persisted idempotency key

        return paymentGatewayService.createPaymentIntent(

                preparation.amount(),

                preparation.currency(),

                preparation.idempotencyKey(),

                buildPaymentMetadata(preparation)
        );
    }


    // ==========================================
    // 7. VALIDATE GATEWAY PAYMENT RESPONSE
    // ==========================================

    private void validateGatewayPaymentIntent(
            PaymentPreparation preparation,
            PaymentIntent paymentIntent) {

        if (paymentIntent == null
                || paymentIntent.getId() == null) {

            throw new PaymentGatewayException(
                    "Invalid payment gateway response"
            );
        }

        // Validate existing gateway identifier

        String existingPaymentIntentId =
                preparation.gatewayPaymentIntentId();

        if (existingPaymentIntentId != null
                && !existingPaymentIntentId.equals(
                        paymentIntent.getId())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }

        // Validate test mode

        if (!Boolean.FALSE.equals(
                paymentIntent.getLivemode())) {

            throw new PaymentGatewayException(
                    "Unexpected payment gateway environment"
            );
        }

        // Validate amount

        long expectedAmount = preparation.amount()
                .movePointRight(2)
                .longValueExact();

        if (paymentIntent.getAmount() == null
                || paymentIntent.getAmount()
                        .longValue() != expectedAmount) {

            throw new PaymentProcessingException(
                    "Gateway payment amount mismatch"
            );
        }

        // Validate currency

        if (!preparation.currency().equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway payment currency mismatch"
            );
        }

        // Validate internal record associations

        Map<String, String> expectedMetadata =
                buildPaymentMetadata(preparation);

        Map<String, String> actualMetadata =
                paymentIntent.getMetadata();

        if (actualMetadata == null) {

            throw new PaymentProcessingException(
                    "Gateway payment metadata is missing"
            );
        }

        for (Map.Entry<String, String> entry
                : expectedMetadata.entrySet()) {

            if (!entry.getValue().equals(
                    actualMetadata.get(entry.getKey()))) {

                throw new PaymentProcessingException(
                        "Gateway payment metadata mismatch"
                );
            }
        }
    }


    // ==========================================
    // 8. INITIATE PAYMENT
    // ==========================================

    @PreAuthorize("hasRole('CUSTOMER')")
    @Transactional(propagation = Propagation.NEVER)
    public PaymentInitiationResponse initiatePayment(
            String email,
            PaymentInitiationRequest request) {

        // Validate gateway and request

        validateGatewayAvailability();

        validatePaymentRequest(request);

        // Transaction 1:
        // Prepare and persist payment records

        PaymentPreparation preparation =
                paymentTransactionService.preparePayment(
                        email,
                        request.getOrderId()
                );

        // External Stripe API call:
        // No database transaction is held

        PaymentIntent paymentIntent =
                createOrRetrievePaymentIntent(preparation);

        // Validate Stripe response

        validateGatewayPaymentIntent(
                preparation,
                paymentIntent
        );

        // Transaction 2:
        // Persist the verified gateway response

        return paymentTransactionService
                .completePaymentInitiation(
                        preparation,
                        paymentIntent
                );
    }

}