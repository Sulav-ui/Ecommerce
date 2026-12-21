package com.ecommerce.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.OrderCancellationRequest;
import com.ecommerce.dto.AdminCancellationRequest;
import com.ecommerce.dto.CancellationRetryRequest;

import com.ecommerce.enums.OrderCancellationStatus;

import com.ecommerce.exception.OrderCancellationNotAllowedException;
import com.ecommerce.exception.PaymentProcessingException;

import com.ecommerce.service.CancellationTransactionService.CancellationPreparation;

@Service
@Transactional(propagation = Propagation.NEVER)
public class OrderCancellationService {

    // ==========================================
    // 1. LOGGER AND CONSTANTS
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    OrderCancellationService.class
            );

    private static final String FINALIZATION_FAILED =
            "CANCELLATION_FINALIZATION_FAILED";

    private static final String FINALIZATION_REVIEW_REQUIRED =
            "CANCELLATION_FINALIZATION_REVIEW_REQUIRED";


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final CancellationTransactionService
            cancellationTransactionService;

    private final CancellationRefundService
            cancellationRefundService;

    private final CancellationFinalizationService
            cancellationFinalizationService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public OrderCancellationService(
            CancellationTransactionService cancellationTransactionService,
            CancellationRefundService cancellationRefundService,
            CancellationFinalizationService cancellationFinalizationService) {

        this.cancellationTransactionService =
                cancellationTransactionService;

        this.cancellationRefundService =
                cancellationRefundService;

        this.cancellationFinalizationService =
                cancellationFinalizationService;
    }


    // ==========================================
    // 4. REQUEST CUSTOMER CANCELLATION
    // ==========================================

    @PreAuthorize("hasRole('CUSTOMER')")
    public CancellationPreparation requestCustomerCancellation(
            String email,
            OrderCancellationRequest request) {

        // Validate and persist cancellation request.

        CancellationPreparation preparation =
                cancellationTransactionService
                        .createCustomerCancellation(
                                email,
                                request
                        );

        LOGGER.info(
                "Customer cancellation requested. "
                        + "Cancellation ID: {}, Order ID: {}",
                preparation.cancellationId(),
                preparation.orderId()
        );

        // Process outside database transaction.

        return processPreparation(preparation);
    }


    // ==========================================
    // 5. REQUEST ADMIN CANCELLATION
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public CancellationPreparation requestAdminCancellation(
            String email,
            AdminCancellationRequest request) {

        CancellationPreparation preparation =
                cancellationTransactionService
                        .createAdminCancellation(
                                email,
                                request
                        );

        LOGGER.info(
                "Administrator cancellation requested. "
                        + "Cancellation ID: {}, Order ID: {}",
                preparation.cancellationId(),
                preparation.orderId()
        );

        return processPreparation(preparation);
    }


    // ==========================================
    // 6. PROCESS EXISTING CANCELLATION
    // ==========================================

    CancellationPreparation processCancellation(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        return processPreparation(preparation);
    }


    // ==========================================
    // 7. PROCESS CANCELLATION PREPARATION
    // ==========================================

    private CancellationPreparation processPreparation(
            CancellationPreparation preparation) {

        validatePreparation(preparation);

        // Return terminal, failed or manual-review cancellation.

        if (shouldStopProcessing(preparation)) {

            return preparation;
        }

        // Finalize an already reconciled PROCESSING cancellation.

        if (isReadyForFinalization(preparation)) {

            return prepareFinalCancellation(preparation);
        }

        // Reconcile existing pending refund instead of
        // initiating another refund.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.REFUND_PENDING) {

            CancellationPreparation refundResult =
                    cancellationRefundService
                            .reconcileRefund(
                                    preparation.cancellationId()
                            );

            return handleRefundResult(refundResult);
        }

        // Prepare REQUESTED or interrupted PROCESSING cancellation.

        CancellationPreparation processing =
                cancellationTransactionService
                        .prepareProcessing(
                                preparation.cancellationId()
                        );

        validatePreparation(processing);

        // Recheck persisted state.

        if (shouldStopProcessing(processing)) {

            return processing;
        }

        // Handle orders that are already fully refunded.

        if (isReadyForFinalization(processing)) {

            return prepareFinalCancellation(processing);
        }

        // Handle cancellation that now references a pending refund.

        if (processing.cancellationStatus()
                == OrderCancellationStatus.REFUND_PENDING) {

            CancellationPreparation refundResult =
                    cancellationRefundService
                            .reconcileRefund(
                                    processing.cancellationId()
                            );

            return handleRefundResult(refundResult);
        }

        // Execute required refund.

        if (processing.refundRequired()) {

            return prepareRefundProcessing(processing);
        }

        throw new PaymentProcessingException(
                "Cancellation financial state is inconsistent"
        );
    }


    // ==========================================
    // 8. PROCESS REQUIRED REFUND
    // ==========================================

    private CancellationPreparation prepareRefundProcessing(
            CancellationPreparation preparation) {

        validatePreparation(preparation);

        if (shouldStopProcessing(preparation)) {

            return preparation;
        }

        // Never issue another refund after reconciliation.

        if (isReadyForFinalization(preparation)) {

            return prepareFinalCancellation(preparation);
        }

        if (preparation.financiallyReconciled()) {

            throw new PaymentProcessingException(
                    "Reconciled cancellation has an invalid status"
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

        if (preparation.refundIdempotencyKey() == null
                || preparation.refundIdempotencyKey().isBlank()) {

            throw new PaymentProcessingException(
                    "Cancellation refund idempotency key is missing"
            );
        }

        // Execute refund using shared refund service.

        CancellationPreparation refundResult =
                cancellationRefundService.processRefund(
                        preparation.cancellationId()
                );

        return handleRefundResult(refundResult);
    }


    // ==========================================
    // 9. HANDLE CANCELLATION REFUND RESULT
    // ==========================================

    private CancellationPreparation handleRefundResult(
            CancellationPreparation preparation) {

        validatePreparation(preparation);

        // Return terminal cancellation.

        if (isTerminal(preparation)) {

            return preparation;
        }

        // Stop if manual review is required.

        if (preparation.manualReviewRequired()) {

            LOGGER.warn(
                    "Cancellation requires manual review. "
                            + "Cancellation ID: {}",
                    preparation.cancellationId()
            );

            return preparation;
        }

        // Failed cancellations require controlled retry.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.FAILED) {

            return preparation;
        }

        // Finalize only after successful financial reconciliation.

        if (isReadyForFinalization(preparation)) {

            return prepareFinalCancellation(preparation);
        }

        // Return pending refund state.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.REFUND_PENDING) {

            LOGGER.info(
                    "Cancellation is awaiting refund confirmation. "
                            + "Cancellation ID: {}",
                    preparation.cancellationId()
            );

            return preparation;
        }

        // Processing may require later reconciliation.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.PROCESSING) {

            return preparation;
        }

        throw new PaymentProcessingException(
                "Unexpected cancellation refund result"
        );
    }


    // ==========================================
    // 10. FINALIZE CANCELLATION
    // ==========================================

    private CancellationPreparation prepareFinalCancellation(
            CancellationPreparation preparation) {

        validatePreparation(preparation);

        if (shouldStopProcessing(preparation)) {

            return preparation;
        }

        // Require successful financial reconciliation.

        if (!preparation.financiallyReconciled()) {

            throw new PaymentProcessingException(
                    "Cancellation refund is not financially reconciled"
            );
        }

        // Require correct cancellation status.

        if (preparation.cancellationStatus()
                != OrderCancellationStatus.PROCESSING) {

            throw new PaymentProcessingException(
                    "Cancellation is not ready for finalization"
            );
        }

        Long cancellationId =
                preparation.cancellationId();

        LOGGER.info(
                "Beginning cancellation finalization. "
                        + "Cancellation ID: {}, Order ID: {}",
                cancellationId,
                preparation.orderId()
        );

        try {

            // Execute finalization in a separate database transaction.
            //
            // 1. Verify financial reconciliation.
            // 2. Cancel undispatched shipment.
            // 3. Restore purchased inventory.
            // 4. Mark order CANCELLED.
            // 5. Mark cancellation COMPLETED.
            // 6. Publish notification.

            CancellationPreparation completed =
                    cancellationFinalizationService
                            .finalizeCancellation(
                                    cancellationId
                            );

            validatePreparation(completed);

            LOGGER.info(
                    "Cancellation finalization returned status {}. "
                            + "Cancellation ID: {}, Order ID: {}",
                    completed.cancellationStatus(),
                    completed.cancellationId(),
                    completed.orderId()
            );

            return completed;

        } catch (
                OrderCancellationNotAllowedException exception) {

            LOGGER.warn(
                    "Cancellation finalization requires review. "
                            + "Cancellation ID: {}",
                    cancellationId,
                    exception
            );

            return handleFinalizationFailure(
                    cancellationId,
                    FINALIZATION_REVIEW_REQUIRED,
                    "Cancellation finalization requires manual review",
                    true
            );

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Cancellation finalization failed. "
                            + "Cancellation ID: {}",
                    cancellationId,
                    exception
            );

            return handleFinalizationFailure(
                    cancellationId,
                    FINALIZATION_FAILED,
                    "Cancellation finalization failed. "
                            + "A controlled retry is required",
                    false
            );
        }
    }


    // ==========================================
    // 11. HANDLE FINALIZATION FAILURE
    // ==========================================

    private CancellationPreparation handleFinalizationFailure(
            Long cancellationId,
            String failureCode,
            String failureReason,
            boolean manualReviewRequired) {

        validateCancellationId(cancellationId);

        // The finalization transaction has already rolled back.
        // Reload the latest committed cancellation state.

        CancellationPreparation latest =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        validatePreparation(latest);

        // Another operation may have completed the cancellation.

        if (shouldStopProcessing(latest)) {

            return latest;
        }

        if (latest.cancellationStatus()
                != OrderCancellationStatus.PROCESSING
                && latest.cancellationStatus()
                != OrderCancellationStatus.REFUND_PENDING) {

            throw new PaymentProcessingException(
                    "Cancellation state changed during finalization"
            );
        }

        // Persist failure in a separate transaction.
        // Keep the dispatch block and refund confirmation intact.

        return cancellationTransactionService.markFailed(
                cancellationId,
                failureCode,
                failureReason,
                manualReviewRequired
        );
    }


    // ==========================================
    // 12. RECONCILE CANCELLATION REFUND
    // ==========================================

    CancellationPreparation reconcileCancellationRefund(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        validatePreparation(preparation);

        if (shouldStopProcessing(preparation)) {

            return preparation;
        }

        // REQUESTED must become PROCESSING before finalization.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.REQUESTED) {

            return processPreparation(preparation);
        }

        // Already reconciled cancellation:
        // retry only finalization, not the refund.

        if (isReadyForFinalization(preparation)) {

            return prepareFinalCancellation(preparation);
        }

        // Recover interrupted processing before refund creation.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.PROCESSING
                && preparation.paymentRefundId() == null) {

            return processPreparation(preparation);
        }

        // Reconcile existing gateway refund.

        CancellationPreparation refundResult =
                cancellationRefundService
                        .reconcileRefund(cancellationId);

        return handleRefundResult(refundResult);
    }


    // ==========================================
    // 13. RECONCILE VERIFIED REFUND SUCCESS
    // ==========================================

    CancellationPreparation reconcileRefundSuccess(
            Long cancellationId,
            Long refundId) {

        validateCancellationId(cancellationId);

        validateRefundId(refundId);

        // Used by verified webhook reconciliation.
        // Refund must already be verified and persisted.

        CancellationPreparation preparation =
                cancellationRefundService
                        .confirmPersistedRefundSuccess(
                                cancellationId,
                                refundId
                        );

        return handleRefundResult(preparation);
    }


    // ==========================================
    // 14. ASSOCIATE CANCELLATION REFUND
    // ==========================================

    CancellationPreparation associateCancellationRefund(
            Long cancellationId,
            Long refundId) {

        validateCancellationId(cancellationId);

        validateRefundId(refundId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        validatePreparation(preparation);

        // RefundTransactionService normally persists this
        // association when creating the refund.

        if (preparation.paymentRefundId() != null) {

            if (!preparation.paymentRefundId()
                    .equals(refundId)) {

                throw new PaymentProcessingException(
                        "Cancellation already references another refund"
                );
            }

            return preparation;
        }

        if (shouldStopProcessing(preparation)
                || preparation.financiallyReconciled()) {

            throw new PaymentProcessingException(
                    "Cancellation cannot accept a refund association"
            );
        }

        return cancellationTransactionService
                .associateRefund(
                        cancellationId,
                        refundId
                );
    }


    // ==========================================
    // 15. RETRY CANCELLATION AS ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public CancellationPreparation retryCancellation(
            String email,
            Long cancellationId,
            CancellationRetryRequest request) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .prepareAdminRetry(
                                email,
                                cancellationId,
                                request
                        );

        LOGGER.info(
                "Administrator cancellation retry requested. "
                        + "Cancellation ID: {}",
                cancellationId
        );

        return processPreparation(preparation);
    }


    // ==========================================
    // 16. PROCESS AUTOMATIC RETRY
    // ==========================================

    CancellationPreparation processAutomaticRetry(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .prepareAutomaticRetry(
                                cancellationId
                        );

        validatePreparation(preparation);

        if (shouldStopProcessing(preparation)) {

            return preparation;
        }

        LOGGER.info(
                "Processing automatic cancellation retry. "
                        + "Cancellation ID: {}",
                cancellationId
        );

        return processPreparation(preparation);
    }


    // ==========================================
    // 17. CHECK TERMINAL STATUS
    // ==========================================

    private boolean isTerminal(
            CancellationPreparation preparation) {

        return preparation.cancellationStatus()
                    == OrderCancellationStatus.COMPLETED

                || preparation.cancellationStatus()
                    == OrderCancellationStatus.REJECTED;
    }


    // ==========================================
    // 18. CHECK WHETHER PROCESSING MUST STOP
    // ==========================================

    private boolean shouldStopProcessing(
            CancellationPreparation preparation) {

        return isTerminal(preparation)

                || preparation.manualReviewRequired()

                || preparation.cancellationStatus()
                    == OrderCancellationStatus.FAILED;
    }


    // ==========================================
    // 19. CHECK FINALIZATION ELIGIBILITY
    // ==========================================

    private boolean isReadyForFinalization(
            CancellationPreparation preparation) {

        return !preparation.manualReviewRequired()

                && preparation.financiallyReconciled()

                && preparation.cancellationStatus()
                    == OrderCancellationStatus.PROCESSING;
    }


    // ==========================================
    // 20. VALIDATE CANCELLATION PREPARATION
    // ==========================================

    private void validatePreparation(
            CancellationPreparation preparation) {

        if (preparation == null) {

            throw new PaymentProcessingException(
                    "Cancellation preparation is required"
            );
        }

        validateCancellationId(
                preparation.cancellationId()
        );

        if (preparation.orderId() == null
                || preparation.orderId() <= 0) {

            throw new PaymentProcessingException(
                    "Cancellation order is missing"
            );
        }

        if (preparation.cancellationStatus() == null) {

            throw new PaymentProcessingException(
                    "Cancellation status is missing"
            );
        }
    }


    // ==========================================
    // 21. VALIDATE CANCELLATION ID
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
    // 22. VALIDATE REFUND ID
    // ==========================================

    private void validateRefundId(
            Long refundId) {

        if (refundId == null || refundId <= 0) {

            throw new IllegalArgumentException(
                    "Valid refund ID is required"
            );
        }
    }

}