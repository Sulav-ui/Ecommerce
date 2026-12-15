package com.ecommerce.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentTransaction;
import com.ecommerce.entity.PaymentRefund;

import com.ecommerce.enums.NotificationType;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PaymentNotificationPublisher {

    private final ApplicationEventPublisher eventPublisher;


    // ==========================================
    // 1. PUBLISH PAYMENT SUCCESS
    // ==========================================

    public void publishPaymentSuccess(
            Payment payment,
            PaymentTransaction transaction) {

        publishPaymentEvent(
                payment,
                transaction,
                NotificationType.PAYMENT_SUCCESS);
    }


    // ==========================================
    // 2. PUBLISH PAYMENT FAILURE
    // ==========================================

    public void publishPaymentFailure(
            Payment payment,
            PaymentTransaction transaction) {

        publishPaymentEvent(
                payment,
                transaction,
                NotificationType.PAYMENT_FAILED);
    }


    // ==========================================
    // 3. PUBLISH PAYMENT CANCELLATION
    // ==========================================

    public void publishPaymentCancellation(
            Payment payment,
            PaymentTransaction transaction) {

        publishPaymentEvent(
                payment,
                transaction,
                NotificationType.PAYMENT_CANCELLED);
    }


    // ==========================================
    // 4. PUBLISH REFUND INITIATED
    // ==========================================

    public void publishRefundInitiated(
            PaymentRefund refund) {

        publishRefundEvent(
                refund,
                NotificationType.REFUND_INITIATED);
    }


    // ==========================================
    // 5. PUBLISH REFUND SUCCESS
    // ==========================================

    public void publishRefundSuccess(
            PaymentRefund refund) {

        publishRefundEvent(
                refund,
                NotificationType.REFUND_SUCCESS);
    }


    // ==========================================
    // 6. PUBLISH REFUND FAILURE
    // ==========================================

    public void publishRefundFailure(
            PaymentRefund refund) {

        publishRefundEvent(
                refund,
                NotificationType.REFUND_FAILED);
    }


    // ==========================================
    // 7. BUILD PAYMENT EVENT
    // ==========================================

    private void publishPaymentEvent(
            Payment payment,
            PaymentTransaction transaction,
            NotificationType notificationType) {

        eventPublisher.publishEvent(

                new PaymentNotificationEvent(

                        payment.getOrder()
                                .getCustomer()
                                .getId(),

                        payment.getId(),

                        transaction.getId(),

                        null,

                        payment.getOrder()
                                .getOrderNumber(),

                        transaction.getAmount(),

                        transaction.getCurrency(),

                        notificationType
                )
        );
    }


    // ==========================================
    // 8. BUILD REFUND EVENT
    // ==========================================

    private void publishRefundEvent(
            PaymentRefund refund,
            NotificationType notificationType) {

        Payment payment = refund.getPayment();

        eventPublisher.publishEvent(

                new PaymentNotificationEvent(

                        payment.getOrder()
                                .getCustomer()
                                .getId(),

                        payment.getId(),

                        null,

                        refund.getId(),

                        payment.getOrder()
                                .getOrderNumber(),

                        refund.getAmount(),

                        refund.getCurrency(),

                        notificationType
                )
        );
    }

}