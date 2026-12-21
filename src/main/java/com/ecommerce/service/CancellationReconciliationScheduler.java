package com.ecommerce.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.service.CancellationTransactionService.CancellationPreparation;

@Component
@ConditionalOnProperty(
        prefix = "app.cancellation.scheduler",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = false
)
public class CancellationReconciliationScheduler {

    // ==========================================
    // 1. LOGGER
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    CancellationReconciliationScheduler.class
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final CancellationTransactionService
            cancellationTransactionService;

    private final OrderCancellationService
            orderCancellationService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationReconciliationScheduler(
            CancellationTransactionService cancellationTransactionService,
            OrderCancellationService orderCancellationService) {

        this.cancellationTransactionService =
                cancellationTransactionService;

        this.orderCancellationService =
                orderCancellationService;
    }


    // ==========================================
    // 4. RUN CANCELLATION RECONCILIATION
    // ==========================================

    @Scheduled(
            fixedDelayString =
                    "${app.cancellation.scheduler.fixed-delay-ms:60000}",
            initialDelayString =
                    "${app.cancellation.scheduler.initial-delay-ms:30000}"
    )
    public void reconcileCancellations() {

        Set<Long> processedIds =
                new HashSet<>();

        LOGGER.debug(
                "Starting cancellation reconciliation cycle"
        );

        // 1. Reconcile pending cancellation records.

        reconcilePendingCancellations(
                processedIds
        );

        // 2. Recover interrupted cancellation processing.

        recoverInterruptedCancellations(
                processedIds
        );

        // 3. Retry eligible failed cancellations.

        retryFailedCancellations(
                processedIds
        );

        LOGGER.debug(
                "Cancellation reconciliation cycle finished. "
                        + "Attempted records: {}",
                processedIds.size()
        );
    }


    // ==========================================
    // 5. RECONCILE PENDING CANCELLATIONS
    // ==========================================

    private void reconcilePendingCancellations(
            Set<Long> processedIds) {

        try {

            List<Long> cancellationIds =
                    cancellationTransactionService
                            .getReconciliationCandidateIds();

            LOGGER.debug(
                    "Cancellation reconciliation candidates: {}",
                    cancellationIds.size()
            );

            for (Long cancellationId : cancellationIds) {

                if (!registerCandidate(
                        cancellationId,
                        processedIds)) {

                    continue;
                }

                reconcileSingleCancellation(
                        cancellationId
                );
            }

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Unable to retrieve cancellation "
                            + "reconciliation candidates",
                    exception
            );
        }
    }


    // ==========================================
    // 6. RECONCILE SINGLE CANCELLATION
    // ==========================================

    private void reconcileSingleCancellation(
            Long cancellationId) {

        try {

            CancellationPreparation result =
                    orderCancellationService
                            .reconcileCancellationRefund(
                                    cancellationId
                            );

            logProcessingResult(
                    result,
                    "Reconciliation"
            );

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Cancellation reconciliation failed. "
                            + "Cancellation ID: {}",
                    cancellationId,
                    exception
            );
        }
    }


    // ==========================================
    // 7. RECOVER INTERRUPTED CANCELLATIONS
    // ==========================================

    private void recoverInterruptedCancellations(
            Set<Long> processedIds) {

        try {

            List<Long> cancellationIds =
                    cancellationTransactionService
                            .getInterruptedProcessingIds();

            LOGGER.debug(
                    "Interrupted cancellation candidates: {}",
                    cancellationIds.size()
            );

            for (Long cancellationId : cancellationIds) {

                if (!registerCandidate(
                        cancellationId,
                        processedIds)) {

                    continue;
                }

                recoverSingleCancellation(
                        cancellationId
                );
            }

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Unable to retrieve interrupted cancellations",
                    exception
            );
        }
    }


    // ==========================================
    // 8. RECOVER SINGLE INTERRUPTED CANCELLATION
    // ==========================================

    private void recoverSingleCancellation(
            Long cancellationId) {

        try {

            CancellationPreparation result =
                    orderCancellationService
                            .reconcileCancellationRefund(
                                    cancellationId
                            );

            logProcessingResult(
                    result,
                    "Interrupted processing recovery"
            );

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Interrupted cancellation recovery failed. "
                            + "Cancellation ID: {}",
                    cancellationId,
                    exception
            );
        }
    }


    // ==========================================
    // 9. RETRY FAILED CANCELLATIONS
    // ==========================================

    private void retryFailedCancellations(
            Set<Long> processedIds) {

        try {

            List<Long> cancellationIds =
                    cancellationTransactionService
                            .getRetryDueCancellationIds();

            LOGGER.debug(
                    "Failed cancellations eligible for retry: {}",
                    cancellationIds.size()
            );

            for (Long cancellationId : cancellationIds) {

                if (!registerCandidate(
                        cancellationId,
                        processedIds)) {

                    continue;
                }

                retrySingleCancellation(
                        cancellationId
                );
            }

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Unable to retrieve failed cancellations "
                            + "eligible for retry",
                    exception
            );
        }
    }


    // ==========================================
    // 10. RETRY SINGLE CANCELLATION
    // ==========================================

    private void retrySingleCancellation(
            Long cancellationId) {

        try {

            CancellationPreparation result =
                    orderCancellationService
                            .processAutomaticRetry(
                                    cancellationId
                            );

            logProcessingResult(
                    result,
                    "Automatic retry"
            );

        } catch (RuntimeException exception) {

            LOGGER.error(
                    "Automatic cancellation retry failed. "
                            + "Cancellation ID: {}",
                    cancellationId,
                    exception
            );
        }
    }


    // ==========================================
    // 11. REGISTER PROCESSING CANDIDATE
    // ==========================================

    private boolean registerCandidate(
            Long cancellationId,
            Set<Long> processedIds) {

        if (cancellationId == null
                || cancellationId <= 0) {

            LOGGER.warn(
                    "Invalid cancellation ID encountered "
                            + "during reconciliation"
            );

            return false;
        }

        // Prevent duplicate processing during
        // the same scheduler cycle.

        return processedIds.add(cancellationId);
    }


    // ==========================================
    // 12. LOG PROCESSING RESULT
    // ==========================================

    private void logProcessingResult(
            CancellationPreparation result,
            String operation) {

        if (result == null) {

            LOGGER.warn(
                    "{} returned no cancellation result",
                    operation
            );

            return;
        }

        if (result.manualReviewRequired()) {

            LOGGER.warn(
                    "{} requires manual review. "
                            + "Cancellation ID: {}, Status: {}",
                    operation,
                    result.cancellationId(),
                    result.cancellationStatus()
            );

            return;
        }

        LOGGER.debug(
                "{} finished. "
                        + "Cancellation ID: {}, "
                        + "Order ID: {}, "
                        + "Status: {}, "
                        + "Financially reconciled: {}",
                operation,
                result.cancellationId(),
                result.orderId(),
                result.cancellationStatus(),
                result.financiallyReconciled()
        );
    }

}