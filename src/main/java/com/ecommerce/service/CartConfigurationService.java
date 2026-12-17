package com.ecommerce.service;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.enums.SettingKey;

@Service
public class CartConfigurationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final int ABSOLUTE_MAX_CART_ITEMS = 100;

    private static final int ABSOLUTE_MAX_QUANTITY_PER_ITEM = 1000;


    // ==========================================
    // 2. VALIDATE CONFIGURATION SNAPSHOT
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
    // 3. GET MAXIMUM CART ITEMS
    // ==========================================

    public int getMaximumCartItems(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int maximumItems = settings.getInteger(
                SettingKey.MAX_CART_ITEMS
        );

        if (maximumItems <= 0
                || maximumItems > ABSOLUTE_MAX_CART_ITEMS) {

            throw new IllegalStateException(
                    "Invalid maximum cart items configuration"
            );
        }

        return maximumItems;
    }


    // ==========================================
    // 4. GET MAXIMUM QUANTITY PER ITEM
    // ==========================================

    public int getMaximumQuantityPerItem(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        int maximumQuantity = settings.getInteger(
                SettingKey.MAX_QUANTITY_PER_ITEM
        );

        if (maximumQuantity <= 0
                || maximumQuantity >
                        ABSOLUTE_MAX_QUANTITY_PER_ITEM) {

            throw new IllegalStateException(
                    "Invalid maximum cart quantity configuration"
            );
        }

        return maximumQuantity;
    }


    // ==========================================
    // 5. VALIDATE CART ITEM COUNT
    // ==========================================

    private void validateCartItemCount(
            long currentItemCount
    ) {

        if (currentItemCount < 0) {

            throw new IllegalArgumentException(
                    "Cart item count cannot be negative"
            );
        }
    }


    // ==========================================
    // 6. VALIDATE POSITIVE QUANTITY
    // ==========================================

    private void validatePositiveQuantity(
            int quantity
    ) {

        if (quantity <= 0) {

            throw new IllegalArgumentException(
                    "Product quantity must be greater than zero"
            );
        }
    }


    // ==========================================
    // 7. CHECK CART ITEM CAPACITY
    // ==========================================

    public boolean canAddNewCartItem(
            long currentItemCount,
            ApplicationSettingSnapshot settings
    ) {

        validateCartItemCount(currentItemCount);

        return currentItemCount
                < getMaximumCartItems(settings);
    }


    // ==========================================
    // 8. GET REMAINING CART ITEM CAPACITY
    // ==========================================

    public int getRemainingCartItemCapacity(
            long currentItemCount,
            ApplicationSettingSnapshot settings
    ) {

        validateCartItemCount(currentItemCount);

        int maximumItems =
                getMaximumCartItems(settings);

        return (int) Math.max(
                0L,
                maximumItems - currentItemCount
        );
    }


    // ==========================================
    // 9. VALIDATE NEW CART ITEM
    // ==========================================

    public void validateNewCartItem(
            long currentItemCount,
            ApplicationSettingSnapshot settings
    ) {

        if (!canAddNewCartItem(
                currentItemCount,
                settings
        )) {

            throw new IllegalArgumentException(
                    "Maximum cart item limit reached. "
                            + "Maximum allowed: "
                            + getMaximumCartItems(settings)
            );
        }
    }


    // ==========================================
    // 10. VALIDATE CART QUANTITY
    // ==========================================

    public void validateQuantity(
            int quantity,
            ApplicationSettingSnapshot settings
    ) {

        validatePositiveQuantity(quantity);

        int maximumQuantity =
                getMaximumQuantityPerItem(settings);

        if (quantity > maximumQuantity) {

            throw new IllegalArgumentException(
                    "Product quantity cannot exceed "
                            + maximumQuantity
                            + " units per cart item"
            );
        }
    }


    // ==========================================
    // 11. GET REMAINING QUANTITY CAPACITY
    // ==========================================

    public int getRemainingQuantityCapacity(
            int currentQuantity,
            ApplicationSettingSnapshot settings
    ) {

        if (currentQuantity < 0) {

            throw new IllegalArgumentException(
                    "Current quantity cannot be negative"
            );
        }

        int maximumQuantity =
                getMaximumQuantityPerItem(settings);

        return Math.max(
                0,
                maximumQuantity - currentQuantity
        );
    }


    // ==========================================
    // 12. CALCULATE UPDATED CART QUANTITY
    // ==========================================

    public int calculateUpdatedQuantity(
            int currentQuantity,
            int additionalQuantity,
            ApplicationSettingSnapshot settings
    ) {

        if (currentQuantity < 0) {

            throw new IllegalArgumentException(
                    "Current quantity cannot be negative"
            );
        }

        validatePositiveQuantity(additionalQuantity);

        long updatedQuantity =
                (long) currentQuantity
                        + additionalQuantity;

        int maximumQuantity =
                getMaximumQuantityPerItem(settings);

        if (updatedQuantity > maximumQuantity) {

            throw new IllegalArgumentException(
                    "Updated product quantity cannot exceed "
                            + maximumQuantity
                            + " units"
            );
        }

        return (int) updatedQuantity;
    }


    // ==========================================
    // 13. VALIDATE QUANTITY UPDATE
    // ==========================================

    public void validateQuantityUpdate(
            int currentQuantity,
            int requestedQuantity,
            ApplicationSettingSnapshot settings
    ) {

        validatePositiveQuantity(currentQuantity);

        validatePositiveQuantity(requestedQuantity);

        int maximumQuantity =
                getMaximumQuantityPerItem(settings);

        // Allow customers to reduce an existing
        // quantity even when it exceeds a newly
        // configured quantity limit.

        if (requestedQuantity < currentQuantity) {

            return;
        }

        if (requestedQuantity > maximumQuantity) {

            throw new IllegalArgumentException(
                    "Product quantity cannot exceed "
                            + maximumQuantity
                            + " units per cart item"
            );
        }
    }


    // ==========================================
    // 14. VALIDATE ADD TO CART
    // ==========================================

    public int validateAddToCart(
            long currentItemCount,
            boolean existingCartItem,
            int currentQuantity,
            int requestedQuantity,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        validateCartItemCount(currentItemCount);

        validatePositiveQuantity(requestedQuantity);

        if (existingCartItem) {

            validatePositiveQuantity(currentQuantity);

            return calculateUpdatedQuantity(
                    currentQuantity,
                    requestedQuantity,
                    settings
            );
        }

        validateNewCartItem(
                currentItemCount,
                settings
        );

        validateQuantity(
                requestedQuantity,
                settings
        );

        return requestedQuantity;
    }


    // ==========================================
    // 15. CHECK COUPONS ENABLED
    // ==========================================

    public boolean isCouponEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isCouponEnabled();
    }


    // ==========================================
    // 16. VALIDATE COUPON AVAILABILITY
    // ==========================================

    public void validateCouponAvailability(
            String couponCode,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        // Checkout without a coupon remains allowed.

        if (couponCode == null
                || couponCode.isBlank()) {

            return;
        }

        if (!isCouponEnabled(settings)) {

            throw new IllegalArgumentException(
                    "Coupons are currently disabled"
            );
        }
    }


    // ==========================================
    // 17. CHECK MAINTENANCE MODE
    // ==========================================

    public boolean isMaintenanceMode(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isMaintenanceMode();
    }


    // ==========================================
    // 18. CHECK CHECKOUT ENABLED
    // ==========================================

    public boolean isCheckoutEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isCheckoutEnabled();
    }


    // ==========================================
    // 19. CHECK CART CHECKOUT AVAILABILITY
    // ==========================================

    public boolean isCartCheckoutAvailable(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return !isMaintenanceMode(settings)

                && isCheckoutEnabled(settings);
    }


    // ==========================================
    // 20. VALIDATE CART CHECKOUT AVAILABILITY
    // ==========================================

    public void validateCartCheckoutAvailability(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (isMaintenanceMode(settings)) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Checkout is temporarily unavailable "
                            + "due to maintenance"
            );
        }

        if (!isCheckoutEnabled(settings)) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Checkout is currently disabled"
            );
        }
    }


    // ==========================================
    // 21. VALIDATE CART NOT EMPTY
    // ==========================================

    public void validateCartNotEmpty(
            long currentItemCount
    ) {

        validateCartItemCount(currentItemCount);

        if (currentItemCount == 0) {

            throw new IllegalArgumentException(
                    "Cannot checkout with an empty cart"
            );
        }
    }


    // ==========================================
    // 22. VALIDATE CART ITEM LIMIT FOR CHECKOUT
    // ==========================================

    public void validateCartItemLimitForCheckout(
            long currentItemCount,
            ApplicationSettingSnapshot settings
    ) {

        validateCartNotEmpty(currentItemCount);

        int maximumItems =
                getMaximumCartItems(settings);

        if (currentItemCount > maximumItems) {

            throw new IllegalArgumentException(
                    "Cart exceeds the maximum allowed "
                            + "number of items. "
                            + "Please remove some products "
                            + "before checkout. "
                            + "Maximum allowed: "
                            + maximumItems
            );
        }
    }


    // ==========================================
    // 23. VALIDATE ITEM QUANTITY FOR CHECKOUT
    // ==========================================

    public void validateItemQuantityForCheckout(
            int quantity,
            ApplicationSettingSnapshot settings
    ) {

        validateQuantity(
                quantity,
                settings
        );
    }


    // ==========================================
    // 24. CHECK CART ITEM LIMIT COMPLIANCE
    // ==========================================

    public boolean isCartWithinItemLimit(
            long currentItemCount,
            ApplicationSettingSnapshot settings
    ) {

        validateCartItemCount(currentItemCount);

        return currentItemCount
                <= getMaximumCartItems(settings);
    }


    // ==========================================
    // 25. CHECK CART QUANTITY COMPLIANCE
    // ==========================================

    public boolean isQuantityWithinLimit(
            int quantity,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return quantity > 0

                && quantity <=
                        getMaximumQuantityPerItem(settings);
    }


    // ==========================================
    // 26. GET MAXIMUM THEORETICAL CART QUANTITY
    // ==========================================

    public long getMaximumTotalCartQuantity(
            ApplicationSettingSnapshot settings
    ) {

        int maximumItems =
                getMaximumCartItems(settings);

        int maximumQuantity =
                getMaximumQuantityPerItem(settings);

        return (long) maximumItems
                * maximumQuantity;
    }


    // ==========================================
    // 27. VALIDATE CART FOR CHECKOUT
    // ==========================================

    public void validateCartForCheckout(
            long currentItemCount,
            String couponCode,
            ApplicationSettingSnapshot settings
    ) {

        validateCartCheckoutAvailability(settings);

        validateCartItemLimitForCheckout(
                currentItemCount,
                settings
        );

        validateCouponAvailability(
                couponCode,
                settings
        );
    }
}