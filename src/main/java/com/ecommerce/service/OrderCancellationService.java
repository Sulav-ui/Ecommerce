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

import com.ecommerce.exception.PaymentProcessingException;

import com.ecommerce.service.CancellationTransactionService
        .CancellationPreparation;

@Service
@Transactional(propagation = Propagation.NEVER)
public class OrderCancellationService {

    // ==========================================
    // 1. LOGGER
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    OrderCancellationService.class
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final CancellationTransactionService
            cancellationTransactionService;

    private final CancellationRefundService
            cancellationRefundService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public OrderCancellationService(
            CancellationTransactionService
                    cancellationTransactionService,
            CancellationRefundService
                    cancellationRefundService) {

        this.cancellationTransactionService =
                cancellationTransactionService;

        this.cancellationRefundService =
                cancellationRefundService;
    }


    // ==========================================
    // 4. REQUEST CUSTOMER CANCELLATION
    // ==========================================

    @PreAuthorize("hasRole('CUSTOMER')")
    public CancellationPreparation requestCustomerCancellation(
            String email,
            OrderCancellationRequest request) {

        // 1. Validate and persist cancellation request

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

        // 2. Process cancellation outside database transaction

        return processPreparation(preparation);
    }


    // ==========================================
    // 5. REQUEST ADMIN CANCELLATION
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public CancellationPreparation requestAdminCancellation(
            String email,
            AdminCancellationRequest request) {

        // 1. Validate and persist cancellation request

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

        // 2. Process cancellation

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

        // 1. Return existing terminal cancellation

        if (isTerminal(preparation)) {

            return preparation;
        }

        // 2. Do not process manual review automatically

        if (preparation.manualReviewRequired()) {

            return preparation;
        }

        // 3. Failed cancellations require retry preparation

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.FAILED) {

            return preparation;
        }

        // 4. Financially reconciled cancellations can
        // proceed directly to finalization preparation

        if (preparation.financiallyReconciled()) {

            return prepareFinalCancellation(preparation);
        }

        // 5. Prepare cancellation processing

        CancellationPreparation processing =
                cancellationTransactionService
                        .prepareProcessing(
                                preparation.cancellationId()
                        );

        // 6. Recheck persisted state

        if (isTerminal(processing)
                || processing.manualReviewRequired()

                || processing.cancellationStatus()
                    == OrderCancellationStatus.FAILED) {

            return processing;
        }

        // 7. Check whether refund is already reconciled

        if (processing.financiallyReconciled()) {

            return prepareFinalCancellation(processing);
        }

        // 8. Execute required refund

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

                || preparation.refundIdempotencyKey()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Cancellation refund idempotency key is missing"
            );
        }

        // Execute refund using the shared refund service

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

        // 1. Return terminal cancellation

        if (isTerminal(preparation)) {

            return preparation;
        }

        // 2. Stop if manual review is required

        if (preparation.manualReviewRequired()) {

            LOGGER.warn(
                    "Cancellation requires manual review. "
                    + "Cancellation ID: {}",
                    preparation.cancellationId()
            );

            return preparation;
        }

        // 3. Stop if cancellation has failed

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.FAILED) {

            return preparation;
        }

        // 4. Proceed only after financial reconciliation

        if (preparation.financiallyReconciled()) {

            return prepareFinalCancellation(preparation);
        }

        // 5. Return pending refund state

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.REFUND_PENDING) {

            LOGGER.info(
                    "Cancellation is awaiting refund confirmation. "
                    + "Cancellation ID: {}",
                    preparation.cancellationId()
            );

            return preparation;
        }

        // 6. Processing may require later reconciliation

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.PROCESSING) {

            return preparation;
        }

        throw new PaymentProcessingException(
                "Unexpected cancellation refund result"
        );
    }


    // ==========================================
    // 10. PREPARE FINAL CANCELLATION
    // ==========================================

    private CancellationPreparation prepareFinalCancellation(
            CancellationPreparation preparation) {

        validatePreparation(preparation);

        if (isTerminal(preparation)
                || preparation.manualReviewRequired()) {

            return preparation;
        }

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.FAILED) {

            return preparation;
        }

        // 1. Require verified financial reconciliation

        if (!preparation.financiallyReconciled()) {

            throw new PaymentProcessingException(
                    "Cancellation refund is not financially reconciled"
            );
        }

        // 2. Verify persisted financial state

        CancellationPreparation verified =
                cancellationTransactionService
                        .verifyFinancialCompletion(
                                preparation.cancellationId()
                        );

        LOGGER.info(
                "Cancellation financial reconciliation completed. "
                + "Cancellation ID: {}, Order ID: {}",
                verified.cancellationId(),
                verified.orderId()
        );

        // ======================================
        // UPCOMING FINALIZATION INTEGRATION
        // ======================================
        //
        // Step 32.13:
        // Restore purchased inventory exactly once.
        //
        // Step 32.14:
        // Cancel undispatched shipment.
        //
        // Step 32.15:
        // Complete cancellation and publish notification.
        //
        // These operations must be performed within
        // one atomic database transaction.
        //
        // Do not mark cancellation COMPLETED here.

        return verified;
    }


    // ==========================================
    // 11. RECONCILE CANCELLATION REFUND
    // ==========================================

    CancellationPreparation reconcileCancellationRefund(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        if (isTerminal(preparation)
                || preparation.manualReviewRequired()) {

            return preparation;
        }

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.FAILED) {

            return preparation;
        }

        if (preparation.financiallyReconciled()) {

            return prepareFinalCancellation(preparation);
        }

        // Interrupted cancellation may not have reached
        // refund processing yet.

        if (preparation.cancellationStatus()
                == OrderCancellationStatus.REQUESTED) {

            return processPreparation(preparation);
        }

        CancellationPreparation refundResult =
                cancellationRefundService
                        .reconcileRefund(cancellationId);

        return handleRefundResult(refundResult);
    }


    // ==========================================
    // 12. RECONCILE VERIFIED REFUND SUCCESS
    // ==========================================

    CancellationPreparation reconcileRefundSuccess(
            Long cancellationId,
            Long refundId) {

        validateCancellationId(cancellationId);

        validateRefundId(refundId);

        // Used by future webhook reconciliation.
        // The refund must already be verified and persisted.

        CancellationPreparation preparation =
                cancellationRefundService
                        .confirmPersistedRefundSuccess(
                                cancellationId,
                                refundId
                        );

        return handleRefundResult(preparation);
    }


    // ==========================================
    // 13. ASSOCIATE CANCELLATION REFUND
    // ==========================================

    CancellationPreparation associateCancellationRefund(
            Long cancellationId,
            Long refundId) {

        validateCancellationId(cancellationId);

        validateRefundId(refundId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .getPreparation(cancellationId);

        // RefundTransactionService now persists the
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

        if (isTerminal(preparation)
                || preparation.financiallyReconciled()
                || preparation.manualReviewRequired()) {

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
    // 14. RETRY CANCELLATION AS ADMIN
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
    // 15. PROCESS AUTOMATIC RETRY
    // ==========================================

    CancellationPreparation processAutomaticRetry(
            Long cancellationId) {

        validateCancellationId(cancellationId);

        CancellationPreparation preparation =
                cancellationTransactionService
                        .prepareAutomaticRetry(
                                cancellationId
                        );

        if (isTerminal(preparation)
                || preparation.manualReviewRequired()

                || preparation.cancellationStatus()
                    == OrderCancellationStatus.FAILED) {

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
    // 16. CHECK TERMINAL STATUS
    // ==========================================

    private boolean isTerminal(
            CancellationPreparation preparation) {

        return preparation.cancellationStatus()
                    == OrderCancellationStatus.COMPLETED

                || preparation.cancellationStatus()
                    == OrderCancellationStatus.REJECTED;
    }


    // ==========================================
    // 17. VALIDATE CANCELLATION PREPARATION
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
    // 18. VALIDATE CANCELLATION ID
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
    // 19. VALIDATE REFUND ID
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