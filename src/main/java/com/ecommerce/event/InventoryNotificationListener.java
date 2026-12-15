package com.ecommerce.event;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Component;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.ecommerce.entity.Customer;

import com.ecommerce.enums.Role;
import com.ecommerce.enums.NotificationType;
import com.ecommerce.enums.NotificationPriority;

import com.ecommerce.repository.CustomerRepository;

import com.ecommerce.service.NotificationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class InventoryNotificationListener {

    private final CustomerRepository customerRepository;

    private final NotificationService notificationService;

    private static final Logger logger =
            LoggerFactory.getLogger(
                    InventoryNotificationListener.class
            );


    // ==========================================
    // HANDLE INVENTORY NOTIFICATION EVENT
    // ==========================================

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(
            propagation = Propagation.REQUIRES_NEW)
    public void handleInventoryNotification(
            InventoryNotificationEvent event) {

        String title;

        String message;

        NotificationPriority priority;


        // ======================================
        // OUT OF STOCK NOTIFICATION
        // ======================================

        if (event.notificationType()
                == NotificationType.OUT_OF_STOCK) {

            title = "Product out of stock";

            message = "Product "
                    + event.productName()
                    + " (SKU: "
                    + event.sku()
                    + ") has no available inventory. "
                    + "Please review and replenish stock.";

            priority = NotificationPriority.URGENT;


        // ======================================
        // LOW STOCK NOTIFICATION
        // ======================================

        } else if (event.notificationType()
                == NotificationType.LOW_STOCK) {

            title = "Low inventory alert";

            message = "Product "
                    + event.productName()
                    + " (SKU: "
                    + event.sku()
                    + ") has only "
                    + event.availableQuantity()
                    + " available units remaining. "
                    + "Low-stock threshold: "
                    + event.lowStockThreshold()
                    + ".";

            priority = NotificationPriority.HIGH;

        } else {

            return;
        }


        // ======================================
        // FIND ACTIVE ADMINISTRATORS
        // ======================================

        List<Customer> administrators =
                customerRepository
                        .findByRoleAndActiveTrue(
                                Role.ADMIN
                        );


        // ======================================
        // NOTIFY ALL ACTIVE ADMINISTRATORS
        // ======================================

        for (Customer administrator : administrators) {

            notificationService.createNotification(

                    administrator.getId(),

                    title,

                    message,

                    event.notificationType(),

                    priority,

                    "PRODUCT",

                    event.productId(),

                    event.eventKey()
            );
        }


        logger.info(

                "Inventory notification generated. "
                        + "Product ID: {}, "
                        + "Type: {}, "
                        + "Recipients: {}",

                event.productId(),

                event.notificationType(),

                administrators.size()
        );
    }

}