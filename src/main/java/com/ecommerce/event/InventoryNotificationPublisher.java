package com.ecommerce.event;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Product;

import com.ecommerce.enums.NotificationType;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class InventoryNotificationPublisher {

    private final ApplicationEventPublisher eventPublisher;


    // ==========================================
    // 1. DETERMINE INVENTORY STATUS
    // ==========================================

    private String determineStockStatus(
            int availableQuantity,
            int lowStockThreshold) {

        if (availableQuantity <= 0) {

            return "OUT_OF_STOCK";
        }

        if (availableQuantity <= lowStockThreshold) {

            return "LOW_STOCK";
        }

        return "IN_STOCK";
    }


    // ==========================================
    // 2. PUBLISH INVENTORY STATUS CHANGE
    // ==========================================

    public void publishStockStatusChange(

            Inventory inventory,

            int previousAvailableQuantity,

            int previousLowStockThreshold) {

        Product product = inventory.getProduct();

        if (!product.isActive() || product.isDeleted()) {

            return;
        }

        int currentAvailableQuantity =
                inventory.getTotalQuantity()
                        - inventory.getReservedQuantity();

        int currentLowStockThreshold =
                inventory.getLowStockThreshold();


        // Determine previous stock status

        String previousStatus =
                determineStockStatus(
                        previousAvailableQuantity,
                        previousLowStockThreshold
                );


        // Determine current stock status

        String currentStatus =
                determineStockStatus(
                        currentAvailableQuantity,
                        currentLowStockThreshold
                );


        // Ignore changes within the same stock status

        if (previousStatus.equals(currentStatus)) {

            return;
        }


        // Do not generate alerts for replenished stock

        if ("IN_STOCK".equals(currentStatus)) {

            return;
        }


        // Determine notification type

        NotificationType notificationType =

                "OUT_OF_STOCK".equals(currentStatus)

                        ? NotificationType.OUT_OF_STOCK

                        : NotificationType.LOW_STOCK;


        // Publish inventory event

        publishInventoryEvent(
                inventory,
                notificationType
        );
    }


    // ==========================================
    // 3. PUBLISH INITIAL INVENTORY ALERT
    // ==========================================

    public void publishInitialInventoryAlert(
            Inventory inventory) {

        Product product = inventory.getProduct();

        if (!product.isActive() || product.isDeleted()) {

            return;
        }

        int availableQuantity =
                inventory.getTotalQuantity()
                        - inventory.getReservedQuantity();

        String stockStatus =
                determineStockStatus(
                        availableQuantity,
                        inventory.getLowStockThreshold()
                );

        if ("OUT_OF_STOCK".equals(stockStatus)) {

            publishInventoryEvent(
                    inventory,
                    NotificationType.OUT_OF_STOCK
            );

        } else if ("LOW_STOCK".equals(stockStatus)) {

            publishInventoryEvent(
                    inventory,
                    NotificationType.LOW_STOCK
            );
        }
    }


    // ==========================================
    // 4. BUILD AND PUBLISH INVENTORY EVENT
    // ==========================================

    private void publishInventoryEvent(

            Inventory inventory,

            NotificationType notificationType) {

        Product product = inventory.getProduct();

        int availableQuantity =
                inventory.getTotalQuantity()
                        - inventory.getReservedQuantity();

        String eventKey =

                notificationType.name()

                        + ":"

                        + product.getId()

                        + ":"

                        + UUID.randomUUID();


        eventPublisher.publishEvent(

                new InventoryNotificationEvent(

                        product.getId(),

                        product.getName(),

                        product.getSku(),

                        availableQuantity,

                        inventory.getLowStockThreshold(),

                        notificationType,

                        eventKey
                )
        );
    }

}