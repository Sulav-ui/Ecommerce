package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.RefundPreparation;
import com.ecommerce.dto.RefundRequest;
import com.ecommerce.dto.PaymentRefundResponse;

import com.ecommerce.exception.PaymentGatewayException;
import com.ecommerce.exception.PaymentProcessingException;

import com.stripe.model.Refund;

@Service
public class RefundService {

    private final PaymentGatewayService paymentGatewayService;

    private final RefundTransactionService refundTransactionService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public RefundService(
            PaymentGatewayService paymentGatewayService,
            RefundTransactionService refundTransactionService) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.refundTransactionService =
                refundTransactionService;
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
    // 3. BUILD REFUND METADATA
    // ==========================================

    private Map<String, String> buildRefundMetadata(
            RefundPreparation preparation) {

        return Map.of(

                "orderId",
                preparation.orderId().toString(),

                "paymentId",
                preparation.paymentId().toString(),

                "transactionId",
                preparation.transactionId().toString(),

                "refundId",
                preparation.refundId().toString(),

                "refundNumber",
                preparation.refundNumber()
        );
    }


    // ==========================================
    // 4. VALIDATE IDEMPOTENCY RETRY WINDOW
    // ==========================================

    private void validateRetryWindow(
            RefundPreparation preparation) {

        LocalDateTime createdAt =
                preparation.createdAt();

        if (createdAt == null
                || !createdAt.plusHours(23)
                        .isAfter(LocalDateTime.now())) {

            throw new PaymentProcessingException(
                    "Refund requires reconciliation before retrying"
            );
        }
    }


    // ==========================================
    // 5. CREATE OR RETRIEVE STRIPE REFUND
    // ==========================================

    private Refund createOrRetrieveRefund(
            RefundPreparation preparation) {

        String gatewayRefundId =
                preparation.gatewayRefundId();

        // Retrieve an existing refund

        if (gatewayRefundId != null
                && !gatewayRefundId.isBlank()) {

            return paymentGatewayService
                    .retrieveRefund(gatewayRefundId);
        }

        // Prevent unsafe retries

        validateRetryWindow(preparation);

        // Create refund using persisted idempotency key

        return paymentGatewayService.createRefund(

                preparation.gatewayPaymentIntentId(),

                preparation.amount(),

                preparation.currency(),

                preparation.idempotencyKey(),

                buildRefundMetadata(preparation)
        );
    }


    // ==========================================
    // 6. VALIDATE STRIPE REFUND RESPONSE
    // ==========================================

    private void validateGatewayRefund(
            RefundPreparation preparation,
            Refund refund) {

        if (refund == null
                || refund.getId() == null
                || refund.getStatus() == null) {

            throw new PaymentGatewayException(
                    "Invalid gateway refund response"
            );
        }

        // Validate existing refund identifier

        if (preparation.gatewayRefundId() != null
                && !preparation.gatewayRefundId()
                        .equals(refund.getId())) {

            throw new PaymentProcessingException(
                    "Gateway refund identifier mismatch"
            );
        }

        // Validate associated PaymentIntent

        if (!preparation.gatewayPaymentIntentId()
                .equals(refund.getPaymentIntent())) {

            throw new PaymentProcessingException(
                    "Refund payment identifier mismatch"
            );
        }

        // Validate refund amount

        long expectedAmount =
                preparation.amount()
                        .movePointRight(2)
                        .longValueExact();

        if (refund.getAmount() == null
                || refund.getAmount().longValue()
                        != expectedAmount) {

            throw new PaymentProcessingException(
                    "Gateway refund amount mismatch"
            );
        }

        // Validate currency

        if (!preparation.currency().equalsIgnoreCase(
                refund.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway refund currency mismatch"
            );
        }

        // Validate refund metadata

        Map<String, String> expectedMetadata =
                buildRefundMetadata(preparation);

        Map<String, String> actualMetadata =
                refund.getMetadata();

        if (actualMetadata == null) {

            throw new PaymentProcessingException(
                    "Gateway refund metadata is missing"
            );
        }

        for (Map.Entry<String, String> entry
                : expectedMetadata.entrySet()) {

            if (!entry.getValue().equals(
                    actualMetadata.get(entry.getKey()))) {

                throw new PaymentProcessingException(
                        "Gateway refund metadata mismatch"
                );
            }
        }
    }


    // ==========================================
    // 7. VALIDATE GATEWAY ENVIRONMENT
    // ==========================================

    private void validateGatewayEnvironment(
            RefundPreparation preparation) {

        var paymentIntent =
                paymentGatewayService.retrievePaymentIntent(
                        preparation.gatewayPaymentIntentId()
                );

        if (paymentIntent == null
                || !Boolean.FALSE.equals(
                        paymentIntent.getLivemode())
                || !preparation.gatewayPaymentIntentId()
                        .equals(paymentIntent.getId())) {

            throw new PaymentProcessingException(
                    "Invalid refund gateway environment"
            );
        }

        if (!"succeeded".equals(
                paymentIntent.getStatus())) {

            throw new PaymentProcessingException(
                    "Gateway payment has not succeeded"
            );
        }
    }


    // ==========================================
    // 8. INITIATE REFUND
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(propagation = Propagation.NEVER)
    public PaymentRefundResponse initiateRefund(
            Long paymentId,
            RefundRequest request,
            String requestedBy) {

        // Validate gateway availability

        validateGatewayAvailability();

        // Transaction 1:
        // Prepare and persist refund record

        RefundPreparation preparation =
                refundTransactionService.prepareRefund(

                        paymentId,

                        request,

                        requestedBy
                );

        // Verify associated Stripe payment

        validateGatewayEnvironment(preparation);

        // External Stripe API call

        Refund refund =
                createOrRetrieveRefund(preparation);

        // Validate gateway response

        validateGatewayRefund(
                preparation,
                refund
        );

        // Transaction 2:
        // Persist and reconcile refund status

        return refundTransactionService
                .completeRefundInitiation(

                        preparation,

                        refund
                );
    }

}