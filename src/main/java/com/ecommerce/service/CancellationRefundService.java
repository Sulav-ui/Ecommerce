package com.ecommerce.service;

import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PaymentRefundResponse;

import com.ecommerce.enums.RefundStatus;
import com.ecommerce.enums.OrderCancellationStatus;

import com.ecommerce.exception.PaymentProcessingException;
import com.ecommerce.exception.OrderCancellationNotAllowedException;

import com.ecommerce.service.CancellationTransactionService
        .CancellationPreparation;

@Service
@Transactional(propagation = Propagation.NEVER)
public class CancellationRefundService {

    // ==========================================
    // 1. LOGGER
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    CancellationRefundService.class
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final RefundService refundService;

    private final CancellationTransactionService
            cancellationTransactionService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationRefundService(
            RefundService refundService,
            CancellationTransactionService
                    cancellationTransactionService) {

        this.refundService = refundService;

        this.cancellationTransactionService =
                cancellationTransactionService;
    }


    // ==========================================
    // 4. VALIDATE CANCELLATION ID
    // ==========================================

    private void validateCancellationId(
            Long cancellationId) {

        if (cancellationId == null
                || cancellationId <= 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation ID is required"
            );
        }
    }


    // ==========================================
    // 5. CHECK TERMINAL CANCELLATION STATUS
    // ==========================================

    private boolean isTerminal(
            CancellationPreparation preparation) {

        return preparation.cancellationStatus()
                    == OrderCancellationStatus.COMPLETED

                || preparation.cancellationStatus()
                    == OrderCancellationStatus.REJECTED;
    }


    // ==========================================
    // 6. VALIDATE REFUND PREPARATION
    // ==========================================

    private void validateRefundPreparation(
            CancellationPreparation preparation) {

        if (preparation == null) {

            throw new PaymentProcessingException(
                    "Cancellation preparation is required"
            );
        }

        validateCancellationId(
                preparation.cancellationId()
        );

        if (preparation.manualReviewRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires manual review"
            );
        }

        if (preparation.cancellationStatus()
                    != OrderCancellationStatus.PROCESSING

                && preparation.cancellationStatus()
                    != OrderCancellationStatus.REFUND_PENDING) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation is not ready for refund processing"
            );
        }

        if (!preparation.refundRequired()) {

            throw new PaymentProcessingException(
                    "Cancellation does not require a refund"
            );
        }

        if (preparation.paymentId() == null
                || preparation.paymentId() <= 0) {

            throw new PaymentProcessingException(
                    "Cancellation payment is missing"
            );
        }

        if (preparation.refundAmount() == null
                || preparation.refundAmount().signum() <= 0) {

            throw new PaymentProcessingException(
                    "Cancellation refund amount must be positive"
            );
        }

        if (!"USD".equalsIgnoreCase(
                preparation.currency())) {

            throw new PaymentProcessingException(
                    "Unsupported cancellation refund currency"
            );
        }

        if (preparation.refundIdempotencyKey() == null
                || preparation.refundIdempotencyKey()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Cancellation refund idempotency key is missing"
            );
        }
    }


    // ==========================================
    // 7. VALIDATE REFUND RESPONSE
    // ==========================================

    private void validateRefundResponse(
            CancellationPreparation preparation,
            PaymentRefundResponse refundResponse) {

        if (refundResponse == null
                || refundResponse.getId() == null
                || refundResponse.getRefundStatus() == null) {

            throw new PaymentProcessingException(
                    "Invalid cancellation refund response"
            );
        }

        if (!Objects.equals(
                preparation.paymentId(),
                refundResponse.getPaymentId())) {

            throw new PaymentProcessingException(
                    "Cancellation refund payment mismatch"
            );
        }

        if (refundResponse.getAmount() == null

                || preparation.refundAmount().compareTo(
                        refundResponse.getAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Cancellation refund amount mismatch"
            );
        }

        if (!preparation.currency().equalsIgnoreCase(
                refundResponse.getCurrency())) {

            throw new PaymentProcessingException(
                    "Cancellation refund currency mismatch"
            );
        }

        if (preparation.paymentRefundId() != null

                && !Objects.equals(
                        preparation.paymentRefundId(),
                        refundResponse.getId())) {

            throw new PaymentProcessingException(
                    "Cancellation refund identifier mismatch"
            );
        }
    }


    // ==========================================
    // 8. VALIDATE PERSISTED REFUND ASSOCIATION
    // ==========================================

    private CancellationPreparation
            validatePersistedRefundAssociation(
                    Long cancellationId,
                    Long refundId) {

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        if (!Objects.equals(
                preparation.paymentRefundId(),
                refundId)) {

            throw new PaymentProcessingException(
                    "Persisted cancellation refund association mismatch"
            );
        }

        return preparation;
    }


    // ==========================================
    // 9. HANDLE SUCCESSFUL REFUND
    // ==========================================

    private CancellationPreparation handleSuccessfulRefund(
            CancellationPreparation preparation,
            PaymentRefundResponse refundResponse) {

        Long cancellationId =
                preparation.cancellationId();

        Long refundId =
                refundResponse.getId();

        CancellationPreparation current =
                validatePersistedRefundAssociation(
                        cancellationId,
                        refundId
                );

        // Prevent duplicate financial confirmation

        if (isTerminal(current)
                || current.financiallyReconciled()) {

            return current;
        }

        if (current.manualReviewRequired()) {

            return current;
        }

        // Confirm verified refund in cancellation record

        CancellationPreparation confirmed =
                cancellationTransactionService
                        .confirmRefundSuccess(
                                cancellationId,
                                refundId
                        );

        if (!confirmed.financiallyReconciled()) {

            throw new PaymentProcessingException(
                    "Cancellation refund is not financially reconciled"
            );
        }

        LOGGER.info(
                "Cancellation refund confirmed. "
                + "Cancellation ID: {}, Refund ID: {}",
                cancellationId,
                refundId
        );

        return confirmed;
    }


    // ==========================================
    // 10. HANDLE PENDING REFUND
    // ==========================================

    private CancellationPreparation handlePendingRefund(
            CancellationPreparation preparation,
            PaymentRefundResponse refundResponse) {

        CancellationPreparation current =
                validatePersistedRefundAssociation(
                        preparation.cancellationId(),
                        refundResponse.getId()
                );

        if (isTerminal(current)
                || current.financiallyReconciled()
                || current.manualReviewRequired()) {

            return current;
        }

        LOGGER.info(
                "Cancellation refund is pending. "
                + "Cancellation ID: {}, Refund ID: {}",
                preparation.cancellationId(),
                refundResponse.getId()
        );

        // Refund association and REFUND_PENDING status
        // were persisted by RefundTransactionService.

        return current;
    }


    // ==========================================
    // 11. HANDLE FAILED REFUND
    // ==========================================

    private CancellationPreparation handleFailedRefund(
            CancellationPreparation preparation,
            PaymentRefundResponse refundResponse) {

        CancellationPreparation current =
                validatePersistedRefundAssociation(
                        preparation.cancellationId(),
                        refundResponse.getId()
                );

        if (isTerminal(current)
                || current.financiallyReconciled()
                || current.manualReviewRequired()) {

            return current;
        }

        String failureCode =
                refundResponse.getRefundStatus()
                        == RefundStatus.CANCELLED

                        ? "CANCELLATION_REFUND_CANCELLED"

                        : "CANCELLATION_REFUND_FAILED";

        String failureReason =
                refundResponse.getFailureReason();

        if (failureReason == null
                || failureReason.isBlank()) {

            failureReason =
                    "Cancellation refund requires manual review";
        }

        // A failed or cancelled gateway refund must
        // not automatically create a replacement refund.

        cancellationTransactionService.markFailed(
                preparation.cancellationId(),
                failureCode,
                failureReason,
                true
        );

        LOGGER.warn(
                "Cancellation refund requires manual review. "
                + "Cancellation ID: {}, Refund ID: {}, Status: {}",
                preparation.cancellationId(),
                refundResponse.getId(),
                refundResponse.getRefundStatus()
        );

        return cancellationTransactionService
                .getPreparation(
                        preparation.cancellationId()
                );
    }


    // ==========================================
    // 12. PROCESS REFUND RESPONSE
    // ==========================================

    private CancellationPreparation processRefundResponse(
            CancellationPreparation preparation,
            PaymentRefundResponse refundResponse) {

        validateRefundResponse(
                preparation,
                refundResponse
        );

        return switch (refundResponse.getRefundStatus()) {

            case SUCCESS ->
                    handleSuccessfulRefund(
                            preparation,
                            refundResponse
                    );

            case INITIATED, PENDING ->
                    handlePendingRefund(
                            preparation,
                            refundResponse
                    );

            case FAILED, CANCELLED ->
                    handleFailedRefund(
                            preparation,
                            refundResponse
                    );
        };
    }


    // ==========================================
    // 13. PROCESS CANCELLATION REFUND
    // ==========================================

    CancellationPreparation processRefund(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        // Return existing result for terminal cancellation

        if (isTerminal(preparation)) {

            return preparation;
        }

        // Do not automatically process manual review

        if (preparation.manualReviewRequired()) {

            return preparation;
        }

        // Refund is already financially reconciled

        if (preparation.financiallyReconciled()) {

            return preparation;
        }

        validateRefundPreparation(preparation);

        LOGGER.info(
                "Processing cancellation refund. "
                + "Cancellation ID: {}",
                cancellationId
        );

        // Execute outside database transaction.
        // RefundService reuses the persisted refund key.

        PaymentRefundResponse refundResponse =
                refundService.initiateCancellationRefund(
                        cancellationId
                );

        return processRefundResponse(
                preparation,
                refundResponse
        );
    }


    // ==========================================
    // 14. RECONCILE CANCELLATION REFUND
    // ==========================================

    CancellationPreparation reconcileRefund(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        if (isTerminal(preparation)
                || preparation.financiallyReconciled()
                || preparation.manualReviewRequired()) {

            return preparation;
        }

        validateRefundPreparation(preparation);

        LOGGER.info(
                "Reconciling cancellation refund. "
                + "Cancellation ID: {}",
                cancellationId
        );

        PaymentRefundResponse refundResponse =
                refundService.reconcileCancellationRefund(
                        cancellationId
                );

        return processRefundResponse(
                preparation,
                refundResponse
        );
    }


    // ==========================================
    // 15. CONFIRM PERSISTED SUCCESSFUL REFUND
    // ==========================================

    CancellationPreparation confirmPersistedRefundSuccess(
            Long cancellationId,
            Long refundId) {

        validateCancellationId(cancellationId);

        if (refundId == null || refundId <= 0) {

            throw new IllegalArgumentException(
                    "Valid refund ID is required"
            );
        }

        CancellationPreparation preparation =
                validatePersistedRefundAssociation(
                        cancellationId,
                        refundId
                );

        if (isTerminal(preparation)
                || preparation.financiallyReconciled()
                || preparation.manualReviewRequired()) {

            return preparation;
        }

        // CancellationTransactionService must verify
        // the persisted refund status, amount,
        // association and financial balance.

        return cancellationTransactionService
                .confirmRefundSuccess(
                        cancellationId,
                        refundId
                );
    }

}