package com.ecommerce.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ecommerce.enums.NotificationPriority;

import com.ecommerce.service.NotificationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PaymentNotificationListener {

    private final NotificationService notificationService;

    private static final Logger logger =
            LoggerFactory.getLogger(
                    PaymentNotificationListener.class);


    // ==========================================
    // 1. HANDLE PAYMENT AND REFUND EVENTS
    // ==========================================

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(
            propagation = Propagation.REQUIRES_NEW)
    public void handlePaymentNotification(
            PaymentNotificationEvent event) {

        String title;

        String message;

        String eventKey;

        String referenceType;

        Long referenceId;

        NotificationPriority priority;

        String formattedAmount =
                event.currency()
                        + " "
                        + event.amount().toPlainString();


        switch (event.notificationType()) {

            // ==================================
            // PAYMENT SUCCESS
            // ==================================

            case PAYMENT_SUCCESS -> {

                title = "Payment successful";

                message = "Your payment of "
                        + formattedAmount
                        + " for order "
                        + event.orderNumber()
                        + " has been completed successfully.";

                priority = NotificationPriority.NORMAL;

                referenceType = "PAYMENT";

                referenceId = event.paymentId();

                eventKey = "PAYMENT_SUCCESS:"
                        + event.paymentId();
            }


            // ==================================
            // PAYMENT FAILED
            // ==================================

            case PAYMENT_FAILED -> {

                title = "Payment failed";

                message = "Your payment of "
                        + formattedAmount
                        + " for order "
                        + event.orderNumber()
                        + " could not be completed. "
                        + "Please check your order "
                        + "before attempting another payment.";

                priority = NotificationPriority.HIGH;

                referenceType = "PAYMENT";

                referenceId = event.paymentId();

                eventKey = "PAYMENT_FAILED:TRANSACTION:"
                        + event.transactionId();
            }


            // ==================================
            // PAYMENT CANCELLED
            // ==================================

            case PAYMENT_CANCELLED -> {

                title = "Payment cancelled";

                message = "Your payment for order "
                        + event.orderNumber()
                        + " has been cancelled.";

                priority = NotificationPriority.HIGH;

                referenceType = "PAYMENT";

                referenceId = event.paymentId();

                eventKey = "PAYMENT_CANCELLED:"
                        + event.paymentId();
            }


            // ==================================
            // REFUND INITIATED
            // ==================================

            case REFUND_INITIATED -> {

                title = "Refund initiated";

                message = "A refund of "
                        + formattedAmount
                        + " has been initiated for order "
                        + event.orderNumber()
                        + ".";

                priority = NotificationPriority.NORMAL;

                referenceType = "REFUND";

                referenceId = event.refundId();

                eventKey = "REFUND_INITIATED:"
                        + event.refundId();
            }


            // ==================================
            // REFUND SUCCESS
            // ==================================

            case REFUND_SUCCESS -> {

                title = "Refund successful";

                message = "Your refund of "
                        + formattedAmount
                        + " for order "
                        + event.orderNumber()
                        + " has been processed successfully. "
                        + "Your bank may require additional "
                        + "time to reflect the refund.";

                priority = NotificationPriority.NORMAL;

                referenceType = "REFUND";

                referenceId = event.refundId();

                eventKey = "REFUND_SUCCESS:"
                        + event.refundId();
            }


            // ==================================
            // REFUND FAILED
            // ==================================

            case REFUND_FAILED -> {

                title = "Refund failed";

                message = "Your refund of "
                        + formattedAmount
                        + " for order "
                        + event.orderNumber()
                        + " could not be completed. "
                        + "Please contact customer support.";

                priority = NotificationPriority.HIGH;

                referenceType = "REFUND";

                referenceId = event.refundId();

                eventKey = "REFUND_FAILED:"
                        + event.refundId();
            }


            default -> {

                return;
            }
        }


        // ======================================
        // CREATE NOTIFICATION
        // ======================================

        notificationService.createNotification(

                event.customerId(),

                title,

                message,

                event.notificationType(),

                priority,

                referenceType,

                referenceId,

                eventKey
        );


        logger.info(
                "Payment notification generated. "
                        + "Payment ID: {}, Type: {}",
                event.paymentId(),
                event.notificationType());
    }

}