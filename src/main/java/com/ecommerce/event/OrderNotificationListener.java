package com.ecommerce.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

import com.ecommerce.service.NotificationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class OrderNotificationListener {

    private final NotificationService notificationService;

    private static final Logger logger =
            LoggerFactory.getLogger(
                    OrderNotificationListener.class);


    // ==========================================
    // 1. HANDLE ORDER NOTIFICATION EVENT
    // ==========================================

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(
            propagation = Propagation.REQUIRES_NEW)
    public void handleOrderNotification(
            OrderNotificationEvent event) {

        String title;

        String message;

        NotificationType notificationType;

        NotificationPriority priority;


        switch (event.orderStatus()) {

            case PLACED -> {

                title = "Order placed successfully";

                message = "Your order "
                        + event.orderNumber()
                        + " has been placed successfully.";

                notificationType =
                        NotificationType.ORDER_PLACED;

                priority =
                        NotificationPriority.NORMAL;
            }


            case CONFIRMED -> {

                title = "Order confirmed";

                message = "Your order "
                        + event.orderNumber()
                        + " has been confirmed.";

                notificationType =
                        NotificationType.ORDER_CONFIRMED;

                priority =
                        NotificationPriority.NORMAL;
            }


            case PROCESSING -> {

                title = "Order is being processed";

                message = "We are preparing your order "
                        + event.orderNumber()
                        + " for shipment.";

                notificationType =
                        NotificationType.ORDER_PROCESSING;

                priority =
                        NotificationPriority.NORMAL;
            }


            case SHIPPED -> {

                title = "Your order has been shipped";

                message = "Your order "
                        + event.orderNumber()
                        + " has been shipped and is on its way.";

                notificationType =
                        NotificationType.ORDER_SHIPPED;

                priority =
                        NotificationPriority.HIGH;
            }


            case OUT_FOR_DELIVERY -> {

                title = "Order out for delivery";

                message = "Your order "
                        + event.orderNumber()
                        + " is out for delivery.";

                notificationType =
                        NotificationType.ORDER_OUT_FOR_DELIVERY;

                priority =
                        NotificationPriority.HIGH;
            }


            case DELIVERED -> {

                title = "Order delivered successfully";

                message = "Your order "
                        + event.orderNumber()
                        + " has been delivered. "
                        + "Thank you for shopping with us!";

                notificationType =
                        NotificationType.ORDER_DELIVERED;

                priority =
                        NotificationPriority.NORMAL;
            }


            case CANCELLED -> {

                title = "Order cancelled";

                message = "Your order "
                        + event.orderNumber()
                        + " has been cancelled.";

                notificationType =
                        NotificationType.ORDER_CANCELLED;

                priority =
                        NotificationPriority.HIGH;
            }


            default -> {

                return;
            }
        }


        // ==========================================
        // GENERATE UNIQUE EVENT KEY
        // ==========================================

        String eventKey =
                notificationType.name()
                        + ":"
                        + event.orderId();


        // ==========================================
        // CREATE NOTIFICATION
        // ==========================================

        notificationService.createNotification(

                event.customerId(),

                title,

                message,

                notificationType,

                priority,

                "ORDER",

                event.orderId(),

                eventKey
        );


        logger.info(
                "Order notification generated. "
                        + "Order ID: {}, Type: {}",
                event.orderId(),
                notificationType);
    }

}