package com.ecommerce.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.service.NotificationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CustomerNotificationListener {

    private final NotificationService notificationService;

    private static final Logger logger =
            LoggerFactory.getLogger(
                    CustomerNotificationListener.class);


    // ==========================================
    // HANDLE CUSTOMER NOTIFICATION EVENT
    // ==========================================

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(
            propagation = Propagation.REQUIRES_NEW)
    public void handleCustomerNotification(
            CustomerNotificationEvent event) {

        notificationService.createNotification(
                event.customerId(),
                event.title(),
                event.message(),
                event.notificationType(),
                event.priority(),
                "CUSTOMER",
                event.customerId(),
                event.eventKey());

        logger.info(
                "Notification generated for customer ID: {}, type: {}",
                event.customerId(),
                event.notificationType());
    }

}