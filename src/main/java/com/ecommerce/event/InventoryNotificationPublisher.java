package com.ecommerce.event;

import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import com.ecommerce.dto.ApplicationSettingSnapshot;

import com.ecommerce.entity.Inventory;
import com.ecommerce.entity.Product;

import com.ecommerce.enums.NotificationType;

import com.ecommerce.service.ApplicationSettingService;
import com.ecommerce.service.InventoryConfigurationService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class InventoryNotificationPublisher {

    // ==========================================
    // DEPENDENCIES
    // ==========================================

    private final ApplicationEventPublisher eventPublisher;

    private final ApplicationSettingService
            applicationSettingService;

    private final InventoryConfigurationService
            inventoryConfigurationService;


    // ==========================================
    // 1. DETERMINE INVENTORY STATUS
    // ==========================================

    private String determineStockStatus(
            int availableQuantity,
            int lowStockThreshold) {

        if (inventoryConfigurationService.isOutOfStock(
                availableQuantity)) {

            return "OUT_OF_STOCK";
        }

        if (inventoryConfigurationService.isLowStock(
                availableQuantity,
                lowStockThreshold)) {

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

        validateInventory(inventory);

        Product product = inventory.getProduct();

        if (!product.isActive() || product.isDeleted()) {

            return;
        }

        int currentAvailableQuantity =
                inventory.getAvailableQuantity();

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

        if (previousAvailableQuantity == 0
                && currentAvailableQuantity > 0) {

            return;
        }


        // Retrieve current application configuration

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Evaluate out-of-stock notification

        if ("OUT_OF_STOCK".equals(currentStatus)) {

            boolean shouldNotify =
                    inventoryConfigurationService
                            .shouldNotifyOutOfStockTransition(
                                    previousAvailableQuantity,
                                    currentAvailableQuantity,
                                    settings
                            );

            if (shouldNotify) {

                publishInventoryEvent(
                        inventory,
                        NotificationType.OUT_OF_STOCK
                );
            }

            return;
        }


        // Evaluate low-stock notification

        if ("LOW_STOCK".equals(currentStatus)) {

            boolean shouldNotify =
                    inventoryConfigurationService
                            .shouldNotifyLowStockTransition(
                                    previousAvailableQuantity,
                                    previousLowStockThreshold,
                                    currentAvailableQuantity,
                                    currentLowStockThreshold,
                                    settings
                            );

            if (shouldNotify) {

                publishInventoryEvent(
                        inventory,
                        NotificationType.LOW_STOCK
                );
            }
        }
    }


    // ==========================================
    // 3. PUBLISH INITIAL INVENTORY ALERT
    // ==========================================

    public void publishInitialInventoryAlert(
            Inventory inventory) {

        validateInventory(inventory);

        Product product = inventory.getProduct();

        if (!product.isActive() || product.isDeleted()) {

            return;
        }

        int availableQuantity =
                inventory.getAvailableQuantity();

        int lowStockThreshold =
                inventory.getLowStockThreshold();

        String stockStatus =
                determineStockStatus(
                        availableQuantity,
                        lowStockThreshold
                );


        // No notification required for healthy inventory

        if ("IN_STOCK".equals(stockStatus)) {

            return;
        }


        // Retrieve application configuration

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();


        // Evaluate initial out-of-stock alert

        if ("OUT_OF_STOCK".equals(stockStatus)) {

            boolean shouldNotify =
                    inventoryConfigurationService
                            .shouldSendOutOfStockNotification(
                                    availableQuantity,
                                    settings
                            );

            if (shouldNotify) {

                publishInventoryEvent(
                        inventory,
                        NotificationType.OUT_OF_STOCK
                );
            }

            return;
        }


        // Evaluate initial low-stock alert

        if ("LOW_STOCK".equals(stockStatus)) {

            boolean shouldNotify =
                    inventoryConfigurationService
                            .shouldSendLowStockNotification(
                                    availableQuantity,
                                    lowStockThreshold,
                                    settings
                            );

            if (shouldNotify) {

                publishInventoryEvent(
                        inventory,
                        NotificationType.LOW_STOCK
                );
            }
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
                inventory.getAvailableQuantity();


        // Generate unique event key

        String eventKey =
                notificationType.name()
                        + ":"
                        + product.getId()
                        + ":"
                        + UUID.randomUUID();


        // Publish inventory notification event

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


    // ==========================================
    // 5. VALIDATE INVENTORY
    // ==========================================

    private void validateInventory(
            Inventory inventory) {

        if (inventory == null) {

            throw new IllegalArgumentException(
                    "Inventory is required"
            );
        }

        if (inventory.getProduct() == null) {

            throw new IllegalArgumentException(
                    "Inventory product is required"
            );
        }

        if (inventory.getProduct().getId() == null) {

            throw new IllegalArgumentException(
                    "Inventory product ID is required"
            );
        }

        if (inventory.getTotalQuantity() < 0) {

            throw new IllegalArgumentException(
                    "Total quantity cannot be negative"
            );
        }

        if (inventory.getReservedQuantity() < 0) {

            throw new IllegalArgumentException(
                    "Reserved quantity cannot be negative"
            );
        }

        if (inventory.getReservedQuantity()
                > inventory.getTotalQuantity()) {

            throw new IllegalArgumentException(
                    "Reserved quantity cannot exceed total quantity"
            );
        }

        if (inventory.getLowStockThreshold() < 0) {

            throw new IllegalArgumentException(
                    "Low-stock threshold cannot be negative"
            );
        }
    }


    // ==========================================
    // 6. CHECK LOW-STOCK NOTIFICATION CONFIGURATION
    // ==========================================

    public boolean isLowStockNotificationEnabled() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return inventoryConfigurationService
                .isLowStockNotificationEnabled(settings);
    }


    // ==========================================
    // 7. CHECK OUT-OF-STOCK NOTIFICATION CONFIGURATION
    // ==========================================

    public boolean isOutOfStockNotificationEnabled() {

        ApplicationSettingSnapshot settings =
                applicationSettingService.getSnapshot();

        return inventoryConfigurationService
                .isOutOfStockNotificationEnabled(settings);
    }
}