package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.RefundPreparation;
import com.ecommerce.dto.RefundRequest;
import com.ecommerce.dto.PaymentRefundResponse;

import com.ecommerce.enums.RefundStatus;

import com.ecommerce.exception.PaymentGatewayException;
import com.ecommerce.exception.PaymentProcessingException;
import com.ecommerce.exception.PaymentRefundNotFoundException;

import com.ecommerce.entity.PaymentRefund;

import com.ecommerce.repository.PaymentRefundRepository;

import com.stripe.model.Refund;

@Service
public class RefundService {

    // ==========================================
    // 1. LOGGER AND CONSTANTS
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RefundService.class);

    private static final int IDEMPOTENCY_RETRY_HOURS = 23;


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final PaymentGatewayService paymentGatewayService;

    private final RefundTransactionService refundTransactionService;

    private final PaymentRefundRepository paymentRefundRepository;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public RefundService(
            PaymentGatewayService paymentGatewayService,
            RefundTransactionService refundTransactionService,
            PaymentRefundRepository paymentRefundRepository) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.refundTransactionService =
                refundTransactionService;

        this.paymentRefundRepository =
                paymentRefundRepository;
    }


    // ==========================================
    // 4. VALIDATE GATEWAY AVAILABILITY
    // ==========================================

    private void validateGatewayAvailability() {

        if (!paymentGatewayService.isEnabled()) {

            throw new PaymentGatewayException(
                    "Payment gateway is currently disabled"
            );
        }
    }


    // ==========================================
    // 5. VALIDATE REFUND PREPARATION
    // ==========================================

    private void validatePreparation(
            RefundPreparation preparation) {

        if (preparation == null) {

            throw new PaymentProcessingException(
                    "Refund preparation is required"
            );
        }

        if (preparation.orderId() == null
                || preparation.paymentId() == null
                || preparation.transactionId() == null
                || preparation.refundId() == null) {

            throw new PaymentProcessingException(
                    "Refund preparation identifiers are missing"
            );
        }

        if (preparation.refundNumber() == null
                || preparation.refundNumber().isBlank()) {

            throw new PaymentProcessingException(
                    "Refund number is missing"
            );
        }

        if (preparation.gatewayPaymentIntentId() == null
                || preparation.gatewayPaymentIntentId()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier is missing"
            );
        }

        if (preparation.amount() == null
                || preparation.amount().signum() <= 0) {

            throw new PaymentProcessingException(
                    "Refund amount must be positive"
            );
        }

        if (!"USD".equalsIgnoreCase(
                preparation.currency())) {

            throw new PaymentProcessingException(
                    "Unsupported refund currency"
            );
        }

        if (preparation.idempotencyKey() == null
                || preparation.idempotencyKey().isBlank()) {

            throw new PaymentProcessingException(
                    "Refund idempotency key is missing"
            );
        }
    }


    // ==========================================
    // 6. BUILD REFUND METADATA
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
    // 7. VALIDATE IDEMPOTENCY RETRY WINDOW
    // ==========================================

    private void validateRetryWindow(
            RefundPreparation preparation) {

        LocalDateTime createdAt =
                preparation.createdAt();

        LocalDateTime now =
                LocalDateTime.now();

        if (createdAt == null
                || createdAt.isAfter(now)

                || !createdAt
                        .plusHours(IDEMPOTENCY_RETRY_HOURS)
                        .isAfter(now)) {

            throw new PaymentProcessingException(
                    "Refund requires reconciliation before retrying"
            );
        }
    }


    // ==========================================
    // 8. GET CURRENT REFUND STATUS
    // ==========================================

    private RefundStatus getCurrentRefundStatus(
            Long refundId) {

        PaymentRefund refund =
                paymentRefundRepository
                        .findById(refundId)
                        .orElseThrow(() ->
                                new PaymentRefundNotFoundException(
                                        "Refund not found"
                                )
                        );

        return refund.getRefundStatus();
    }


    // ==========================================
    // 9. CHECK TERMINAL REFUND STATUS
    // ==========================================

    private boolean isTerminalRefundStatus(
            RefundStatus refundStatus) {

        return refundStatus == RefundStatus.SUCCESS

                || refundStatus == RefundStatus.FAILED

                || refundStatus == RefundStatus.CANCELLED;
    }


    // ==========================================
    // 10. CREATE OR RETRIEVE STRIPE REFUND
    // ==========================================

    private Refund createOrRetrieveRefund(
            RefundPreparation preparation) {

        String gatewayRefundId =
                preparation.gatewayRefundId();

        // 1. Retrieve an existing gateway refund

        if (gatewayRefundId != null
                && !gatewayRefundId.isBlank()) {

            LOGGER.debug(
                    "Retrieving existing gateway refund. "
                    + "Refund ID: {}",
                    preparation.refundId()
            );

            return paymentGatewayService
                    .retrieveRefund(gatewayRefundId);
        }

        // 2. Check current persisted refund status

        RefundStatus currentStatus =
                getCurrentRefundStatus(
                        preparation.refundId()
                );

        // 3. Never recreate a terminal refund

        if (isTerminalRefundStatus(currentStatus)) {

            throw new PaymentProcessingException(
                    "Terminal refund requires reconciliation"
            );
        }

        // 4. Pending refund must have a gateway identifier

        if (currentStatus == RefundStatus.PENDING) {

            throw new PaymentProcessingException(
                    "Pending refund is missing its gateway identifier"
            );
        }

        // 5. Only initiated refunds can be submitted

        if (currentStatus != RefundStatus.INITIATED) {

            throw new PaymentProcessingException(
                    "Refund is not eligible for gateway submission"
            );
        }

        // 6. Prevent unsafe retries

        validateRetryWindow(preparation);

        // 7. Create refund using persisted idempotency key

        LOGGER.debug(
                "Submitting refund to payment gateway. "
                + "Refund ID: {}",
                preparation.refundId()
        );

        return paymentGatewayService.createRefund(

                preparation.gatewayPaymentIntentId(),

                preparation.amount(),

                preparation.currency(),

                preparation.idempotencyKey(),

                buildRefundMetadata(preparation)
        );
    }


    // ==========================================
    // 11. VALIDATE STRIPE REFUND RESPONSE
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

        // 1. Validate existing refund identifier

        if (preparation.gatewayRefundId() != null
                && !preparation.gatewayRefundId()
                        .equals(refund.getId())) {

            throw new PaymentProcessingException(
                    "Gateway refund identifier mismatch"
            );
        }

        // 2. Validate associated PaymentIntent

        if (!preparation.gatewayPaymentIntentId()
                .equals(refund.getPaymentIntent())) {

            throw new PaymentProcessingException(
                    "Refund payment identifier mismatch"
            );
        }

        // 3. Validate refund amount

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

        // 4. Validate currency

        if (!preparation.currency().equalsIgnoreCase(
                refund.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway refund currency mismatch"
            );
        }

        // 5. Validate refund metadata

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
    // 12. VALIDATE GATEWAY ENVIRONMENT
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

        if (!preparation.currency().equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway payment currency mismatch"
            );
        }
    }


    // ==========================================
    // 13. EXECUTE PREPARED REFUND
    // ==========================================

    private PaymentRefundResponse executePreparedRefund(
            RefundPreparation preparation) {

        // 1. Validate gateway availability

        validateGatewayAvailability();

        // 2. Validate persisted preparation

        validatePreparation(preparation);

        // 3. Refresh refund preparation

        RefundPreparation currentPreparation =
                refundTransactionService
                        .getRefundPreparation(
                                preparation.refundId()
                        );

        validatePreparation(currentPreparation);

        // 4. Validate immutable refund information

        validatePreparationConsistency(
                preparation,
                currentPreparation
        );

        // 5. Verify associated Stripe payment

        validateGatewayEnvironment(
                currentPreparation
        );

        // 6. External gateway request

        Refund refund =
                createOrRetrieveRefund(
                        currentPreparation
                );

        // 7. Validate gateway response

        validateGatewayRefund(
                currentPreparation,
                refund
        );

        // 8. Persist verified refund result

        PaymentRefundResponse response =
                refundTransactionService
                        .completeRefundInitiation(
                                currentPreparation,
                                refund
                        );

        LOGGER.info(
                "Refund reconciled. Refund ID: {}, Status: {}",
                currentPreparation.refundId(),
                response.getRefundStatus()
        );

        return response;
    }


    // ==========================================
    // 14. VALIDATE PREPARATION CONSISTENCY
    // ==========================================

    private void validatePreparationConsistency(
            RefundPreparation original,
            RefundPreparation current) {

        if (!original.orderId().equals(
                current.orderId())

                || !original.paymentId().equals(
                        current.paymentId())

                || !original.transactionId().equals(
                        current.transactionId())

                || !original.refundId().equals(
                        current.refundId())

                || !original.refundNumber().equals(
                        current.refundNumber())

                || !original.gatewayPaymentIntentId().equals(
                        current.gatewayPaymentIntentId())

                || !original.idempotencyKey().equals(
                        current.idempotencyKey())

                || original.amount().compareTo(
                        current.amount()) != 0

                || !original.currency().equalsIgnoreCase(
                        current.currency())) {

            throw new PaymentProcessingException(
                    "Refund preparation details have changed"
            );
        }

        if (original.gatewayRefundId() != null

                && !original.gatewayRefundId().equals(
                        current.gatewayRefundId())) {

            throw new PaymentProcessingException(
                    "Refund gateway identifier has changed"
            );
        }
    }


    // ==========================================
    // 15. INITIATE ADMIN REFUND
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(propagation = Propagation.NEVER)
    public PaymentRefundResponse initiateRefund(
            Long paymentId,
            RefundRequest request,
            String requestedBy) {

        // 1. Validate gateway availability

        validateGatewayAvailability();

        // 2. Prepare and persist administrator refund

        RefundPreparation preparation =
                refundTransactionService.prepareRefund(

                        paymentId,

                        request,

                        requestedBy
                );

        // 3. Execute external refund

        return executePreparedRefund(
                preparation
        );
    }


    // ==========================================
    // 16. INITIATE CANCELLATION REFUND
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    PaymentRefundResponse initiateCancellationRefund(
            Long cancellationId) {

        if (cancellationId == null
                || cancellationId <= 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation ID is required"
            );
        }

        // 1. Validate gateway availability

        validateGatewayAvailability();

        // 2. Prepare refund from persisted cancellation

        RefundPreparation preparation =
                refundTransactionService
                        .prepareCancellationRefund(
                                cancellationId
                        );

        // 3. Execute refund using persisted key

        return executePreparedRefund(
                preparation
        );
    }


    // ==========================================
    // 17. RECONCILE EXISTING REFUND
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    PaymentRefundResponse reconcileExistingRefund(
            Long refundId) {

        if (refundId == null || refundId <= 0) {

            throw new IllegalArgumentException(
                    "Valid refund ID is required"
            );
        }

        // 1. Validate gateway availability

        validateGatewayAvailability();

        // 2. Load persisted refund preparation

        RefundPreparation preparation =
                refundTransactionService
                        .getRefundPreparation(refundId);

        validatePreparation(preparation);

        // 3. Require an existing gateway identifier

        if (preparation.gatewayRefundId() == null
                || preparation.gatewayRefundId()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Gateway refund identifier is missing"
            );
        }

        // 4. Retrieve and reconcile existing refund

        return executePreparedRefund(
                preparation
        );
    }


    // ==========================================
    // 18. RECONCILE CANCELLATION REFUND
    // ==========================================

    @Transactional(propagation = Propagation.NEVER)
    PaymentRefundResponse reconcileCancellationRefund(
            Long cancellationId) {

        if (cancellationId == null
                || cancellationId <= 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation ID is required"
            );
        }

        // 1. Validate gateway availability

        validateGatewayAvailability();

        // 2. Load or safely prepare cancellation refund

        RefundPreparation preparation =
                refundTransactionService
                        .prepareCancellationRefund(
                                cancellationId
                        );

        // 3. Execute or retrieve existing refund

        return executePreparedRefund(
                preparation
        );
    }

}