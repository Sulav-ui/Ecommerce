package com.ecommerce.scheduler;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ecommerce.service.PaymentCancellationService;
import com.ecommerce.service.PaymentGatewayService;
import com.ecommerce.service.PaymentTransactionService;

@Component
public class PaymentReconciliationScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(
                    PaymentReconciliationScheduler.class
            );

    private static final int BATCH_SIZE = 100;

    private final PaymentGatewayService paymentGatewayService;

    private final PaymentTransactionService paymentTransactionService;

    private final PaymentCancellationService paymentCancellationService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentReconciliationScheduler(
            PaymentGatewayService paymentGatewayService,
            PaymentTransactionService paymentTransactionService,
            PaymentCancellationService paymentCancellationService) {

        this.paymentGatewayService =
                paymentGatewayService;

        this.paymentTransactionService =
                paymentTransactionService;

        this.paymentCancellationService =
                paymentCancellationService;
    }


    // ==========================================
    // 2. RETRIEVE EXPIRED ORDER IDS
    // ==========================================

    private List<Long> collectExpiredOrderIds() {

        List<Long> orderIds = new ArrayList<>();

        int page = 0;

        while (true) {

            List<Long> batch =
                    paymentTransactionService
                            .getExpiredOrderIdsWithPayments(
                                    page,
                                    BATCH_SIZE
                            );

            orderIds.addAll(batch);

            if (batch.size() < BATCH_SIZE) {

                break;
            }

            page++;
        }

        return orderIds;
    }


    // ==========================================
    // 3. RECONCILE EXPIRED PAYMENTS
    // ==========================================

    @Scheduled(
            fixedDelayString =
                    "${payment.reconciliation.scheduler-delay:60000}",

            initialDelayString =
                    "${payment.reconciliation.initial-delay:60000}"
    )
    public void reconcileExpiredPayments() {

        // Skip reconciliation when Stripe is disabled

        if (!paymentGatewayService.isEnabled()) {

            return;
        }

        List<Long> expiredOrderIds =
                collectExpiredOrderIds();

        if (expiredOrderIds.isEmpty()) {

            return;
        }

        logger.info(
                "Found {} expired orders with payments",
                expiredOrderIds.size()
        );

        int cancelledCount = 0;

        int unresolvedCount = 0;

        int failedCount = 0;

        for (Long orderId : expiredOrderIds) {

            try {

                boolean cancelled =
                        paymentCancellationService
                                .cancelPayment(orderId);

                if (cancelled) {

                    cancelledCount++;

                    logger.info(
                            "Expired payment cancelled for order ID: {}",
                            orderId
                    );

                } else {

                    unresolvedCount++;

                    logger.info(
                            "Order ID {} was not cancelled",
                            orderId
                    );
                }

            } catch (Exception exception) {

                failedCount++;

                logger.warn(
                        "Payment reconciliation failed for order ID: {}. Error type: {}",
                        orderId,
                        exception.getClass().getSimpleName()
                );
            }
        }

        logger.info(
                "Payment reconciliation completed. "
                + "Cancelled: {}, Not cancelled: {}, Failed: {}",

                cancelledCount,

                unresolvedCount,

                failedCount
        );
    }

}