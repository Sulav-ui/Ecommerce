package com.ecommerce.service;

import java.time.LocalDateTime;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.enums.SettingKey;

@Service
public class InventoryConfigurationService {

    // ==========================================
    // 1. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private void validateSettings(
            ApplicationSettingSnapshot settings
    ) {

        if (settings == null) {

            throw new IllegalStateException(
                    "Application configuration snapshot is required"
            );
        }
    }


    // ==========================================
    // 2. GET DEFAULT LOW STOCK THRESHOLD
    // ==========================================

    public int getDefaultLowStockThreshold(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int threshold = settings.getInteger(
                SettingKey.DEFAULT_LOW_STOCK_THRESHOLD
        );

        if (threshold < 0) {

            throw new IllegalStateException(
                    "Default low stock threshold cannot be negative"
            );
        }

        return threshold;
    }


    // ==========================================
    // 3. GET STOCK RESERVATION DURATION
    // ==========================================

    public int getStockReservationMinutes(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int reservationMinutes = settings.getInteger(
                SettingKey.STOCK_RESERVATION_MINUTES
        );

        if (reservationMinutes <= 0) {

            throw new IllegalStateException(
                    "Stock reservation duration must be positive"
            );
        }

        return reservationMinutes;
    }


    // ==========================================
    // 4. CALCULATE STOCK RESERVATION EXPIRATION
    // ==========================================

    public LocalDateTime calculateReservationExpiration(
            LocalDateTime reservedAt,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (reservedAt == null) {

            throw new IllegalArgumentException(
                    "Stock reservation timestamp is required"
            );
        }

        int reservationMinutes =
                getStockReservationMinutes(settings);

        return reservedAt.plusMinutes(
                reservationMinutes
        );
    }


    // ==========================================
    // 5. CHECK RESERVATION EXPIRATION
    // ==========================================

    public boolean isReservationExpired(
            LocalDateTime expiresAt,
            LocalDateTime currentTime
    ) {

        if (expiresAt == null) {

            throw new IllegalArgumentException(
                    "Reservation expiration timestamp is required"
            );
        }

        if (currentTime == null) {

            throw new IllegalArgumentException(
                    "Current timestamp is required"
            );
        }

        return !currentTime.isBefore(expiresAt);
    }


    // ==========================================
    // 6. CHECK LOW STOCK NOTIFICATIONS ENABLED
    // ==========================================

    public boolean isLowStockNotificationEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.getBoolean(
                SettingKey.LOW_STOCK_NOTIFICATION_ENABLED
        );
    }


    // ==========================================
    // 7. CHECK OUT OF STOCK NOTIFICATIONS ENABLED
    // ==========================================

    public boolean isOutOfStockNotificationEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.getBoolean(
                SettingKey.OUT_OF_STOCK_NOTIFICATION_ENABLED
        );
    }


    // ==========================================
    // 8. VALIDATE AVAILABLE QUANTITY
    // ==========================================

    private void validateAvailableQuantity(
            int availableQuantity
    ) {

        if (availableQuantity < 0) {

            throw new IllegalArgumentException(
                    "Available stock quantity cannot be negative"
            );
        }
    }


    // ==========================================
    // 9. VALIDATE LOW STOCK THRESHOLD
    // ==========================================

    private void validateLowStockThreshold(
            int lowStockThreshold
    ) {

        if (lowStockThreshold < 0) {

            throw new IllegalArgumentException(
                    "Low stock threshold cannot be negative"
            );
        }
    }


    // ==========================================
    // 10. CHECK OUT OF STOCK
    // ==========================================

    public boolean isOutOfStock(
            int availableQuantity
    ) {

        validateAvailableQuantity(
                availableQuantity
        );

        return availableQuantity == 0;
    }


    // ==========================================
    // 11. CHECK LOW STOCK
    // ==========================================

    public boolean isLowStock(
            int availableQuantity,
            int lowStockThreshold
    ) {

        validateAvailableQuantity(
                availableQuantity
        );

        validateLowStockThreshold(
                lowStockThreshold
        );

        return availableQuantity > 0

                && availableQuantity <= lowStockThreshold;
    }


    // ==========================================
    // 12. CHECK SUFFICIENT STOCK
    // ==========================================

    public boolean hasSufficientStock(
            int availableQuantity,
            int requestedQuantity
    ) {

        validateAvailableQuantity(
                availableQuantity
        );

        if (requestedQuantity <= 0) {

            throw new IllegalArgumentException(
                    "Requested stock quantity must be positive"
            );
        }

        return availableQuantity >= requestedQuantity;
    }


    // ==========================================
    // 13. CHECK LOW STOCK NOTIFICATION ELIGIBILITY
    // ==========================================

    public boolean shouldSendLowStockNotification(
            int availableQuantity,
            int lowStockThreshold,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        boolean lowStock = isLowStock(
                availableQuantity,
                lowStockThreshold
        );

        return isLowStockNotificationEnabled(settings)

                && lowStock;
    }


    // ==========================================
    // 14. CHECK OUT OF STOCK NOTIFICATION ELIGIBILITY
    // ==========================================

    public boolean shouldSendOutOfStockNotification(
            int availableQuantity,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        boolean outOfStock =
                isOutOfStock(availableQuantity);

        return isOutOfStockNotificationEnabled(settings)

                && outOfStock;
    }


    // ==========================================
    // 15. CHECK LOW STOCK STATUS TRANSITION
    // ==========================================

    public boolean shouldNotifyLowStockTransition(
            int previousAvailableQuantity,
            int previousLowStockThreshold,
            int currentAvailableQuantity,
            int currentLowStockThreshold,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        boolean previouslyLowStock = isLowStock(
                previousAvailableQuantity,
                previousLowStockThreshold
        );

        boolean currentlyLowStock = isLowStock(
                currentAvailableQuantity,
                currentLowStockThreshold
        );

        // Do not send low stock notifications when
        // inventory is recovering from out of stock.

        if (previousAvailableQuantity == 0) {

            return false;
        }

        return isLowStockNotificationEnabled(settings)

                && !previouslyLowStock

                && currentlyLowStock;
    }


    // ==========================================
    // 16. CHECK OUT OF STOCK STATUS TRANSITION
    // ==========================================

    public boolean shouldNotifyOutOfStockTransition(
            int previousAvailableQuantity,
            int currentAvailableQuantity,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        validateAvailableQuantity(
                previousAvailableQuantity
        );

        validateAvailableQuantity(
                currentAvailableQuantity
        );

        return isOutOfStockNotificationEnabled(settings)

                && previousAvailableQuantity > 0

                && currentAvailableQuantity == 0;
    }
}