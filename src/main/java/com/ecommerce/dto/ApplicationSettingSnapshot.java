package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.SettingDataType;
import com.ecommerce.enums.SettingKey;
import com.ecommerce.exception.InvalidSettingValueException;
import com.ecommerce.util.ApplicationSettingValidator;

public final class ApplicationSettingSnapshot {

    // ==========================================
    // 1. IMMUTABLE CONFIGURATION FIELDS
    // ==========================================

    private final Map<SettingKey, String> settings;

    private final Instant capturedAt;


    // ==========================================
    // 2. CONSTRUCTOR
    // ==========================================

    public ApplicationSettingSnapshot(
            Map<SettingKey, String> settings,
            ApplicationSettingValidator validator
    ) {

        if (settings == null || settings.isEmpty()) {

            throw new IllegalStateException(
                    "Application configuration is missing"
            );
        }

        if (validator == null) {

            throw new IllegalArgumentException(
                    "Application setting validator is required"
            );
        }

        Map<SettingKey, String> validatedSettings =
                new EnumMap<>(SettingKey.class);

        for (SettingKey key : SettingKey.values()) {

            String value = settings.get(key);

            if (value == null) {

                throw new IllegalStateException(
                        "Required application setting is missing: "
                                + key
                );
            }

            try {

                String normalizedValue =
                        validator.validateAndNormalize(
                                key,
                                value
                        );

                validatedSettings.put(
                        key,
                        normalizedValue
                );

            } catch (InvalidSettingValueException exception) {

                throw new IllegalStateException(
                        "Invalid stored application setting: "
                                + key,
                        exception
                );
            }
        }

        this.settings = Collections.unmodifiableMap(
                validatedSettings
        );

        this.capturedAt = Instant.now();
    }


    // ==========================================
    // 3. GET SNAPSHOT CAPTURE TIME
    // ==========================================

    public Instant getCapturedAt() {

        return capturedAt;
    }


    // ==========================================
    // 4. GET RAW CONFIGURATION VALUE
    // ==========================================

    public String getValue(SettingKey key) {

        if (key == null) {

            throw new IllegalArgumentException(
                    "Setting key is required"
            );
        }

        String value = settings.get(key);

        if (value == null) {

            throw new IllegalStateException(
                    "Application setting is missing: " + key
            );
        }

        return value;
    }


    // ==========================================
    // 5. VALIDATE EXPECTED DATA TYPE
    // ==========================================

    private void validateDataType(
            SettingKey key,
            SettingDataType expectedType
    ) {

        if (key == null) {

            throw new IllegalArgumentException(
                    "Setting key is required"
            );
        }

        if (key.getDataType() != expectedType) {

            throw new IllegalArgumentException(
                    "Setting "
                            + key
                            + " does not support data type "
                            + expectedType
            );
        }
    }


    // ==========================================
    // 6. GET STRING VALUE
    // ==========================================

    public String getString(SettingKey key) {

        validateDataType(
                key,
                SettingDataType.STRING
        );

        return getValue(key);
    }


    // ==========================================
    // 7. GET INTEGER VALUE
    // ==========================================

    public int getInteger(SettingKey key) {

        validateDataType(
                key,
                SettingDataType.INTEGER
        );

        return Integer.parseInt(
                getValue(key)
        );
    }


    // ==========================================
    // 8. GET DECIMAL VALUE
    // ==========================================

    public BigDecimal getDecimal(SettingKey key) {

        validateDataType(
                key,
                SettingDataType.DECIMAL
        );

        return new BigDecimal(
                getValue(key)
        );
    }


    // ==========================================
    // 9. GET BOOLEAN VALUE
    // ==========================================

    public boolean getBoolean(SettingKey key) {

        validateDataType(
                key,
                SettingDataType.BOOLEAN
        );

        return Boolean.parseBoolean(
                getValue(key)
        );
    }


    // ==========================================
    // 10. GENERAL CONFIGURATION
    // ==========================================

    public String getStoreName() {

        return getString(
                SettingKey.STORE_NAME
        );
    }

    public String getCurrency() {

        return getString(
                SettingKey.STORE_CURRENCY
        );
    }

    public String getStoreTimezone() {

        return getString(
                SettingKey.STORE_TIMEZONE
        );
    }

    public boolean isMaintenanceMode() {

        return getBoolean(
                SettingKey.MAINTENANCE_MODE
        );
    }


    // ==========================================
    // 11. SHIPPING CONFIGURATION
    // ==========================================

    public boolean isShippingEnabled() {

        return getBoolean(
                SettingKey.SHIPPING_ENABLED
        );
    }

    public BigDecimal getDefaultShippingCharge() {

        return getDecimal(
                SettingKey.DEFAULT_SHIPPING_CHARGE
        );
    }

    public boolean isFreeShippingEnabled() {

        return getBoolean(
                SettingKey.FREE_SHIPPING_ENABLED
        );
    }

    public BigDecimal getFreeShippingThreshold() {

        return getDecimal(
                SettingKey.FREE_SHIPPING_THRESHOLD
        );
    }


    // ==========================================
    // 12. TAX CONFIGURATION
    // ==========================================

    public boolean isTaxEnabled() {

        return getBoolean(
                SettingKey.TAX_ENABLED
        );
    }

    public BigDecimal getDefaultTaxPercentage() {

        return getDecimal(
                SettingKey.DEFAULT_TAX_PERCENTAGE
        );
    }

    public boolean isTaxOnShipping() {

        return getBoolean(
                SettingKey.TAX_ON_SHIPPING
        );
    }


    // ==========================================
    // 13. PAYMENT CONFIGURATION
    // ==========================================

    public boolean isCreditCardEnabled() {

        return getBoolean(
                SettingKey.CREDIT_CARD_ENABLED
        );
    }

    public boolean isDebitCardEnabled() {

        return getBoolean(
                SettingKey.DEBIT_CARD_ENABLED
        );
    }

    public BigDecimal getMinimumOrderAmount() {

        return getDecimal(
                SettingKey.MINIMUM_ORDER_AMOUNT
        );
    }

    public BigDecimal getMaximumOrderAmount() {

        return getDecimal(
                SettingKey.MAXIMUM_ORDER_AMOUNT
        );
    }


    // ==========================================
    // 14. CHECK CONFIGURED PAYMENT METHOD
    // ==========================================

    public boolean isPaymentMethodConfigured(
            PaymentMethod paymentMethod
    ) {

        if (paymentMethod == null) {

            return false;
        }

        return switch (paymentMethod) {

            case CREDIT_CARD ->
                    isCreditCardEnabled();

            case DEBIT_CARD ->
                    isDebitCardEnabled();

            case CASH_ON_DELIVERY,
                 UPI,
                 NET_BANKING,
                 WALLET -> false;
        };
    }


    // ==========================================
    // 15. GET CONFIGURED PAYMENT METHODS
    // ==========================================

    public List<PaymentMethod> getConfiguredPaymentMethods() {

        List<PaymentMethod> paymentMethods =
                new ArrayList<>();

        for (PaymentMethod paymentMethod
                : PaymentMethod.values()) {

            if (isPaymentMethodConfigured(paymentMethod)) {

                paymentMethods.add(paymentMethod);
            }
        }

        return List.copyOf(paymentMethods);
    }


    // ==========================================
    // 16. INVENTORY CONFIGURATION
    // ==========================================

    public int getDefaultLowStockThreshold() {

        return getInteger(
                SettingKey.DEFAULT_LOW_STOCK_THRESHOLD
        );
    }

    public int getStockReservationMinutes() {

        return getInteger(
                SettingKey.STOCK_RESERVATION_MINUTES
        );
    }

    public boolean isLowStockNotificationEnabled() {

        return getBoolean(
                SettingKey.LOW_STOCK_NOTIFICATION_ENABLED
        );
    }

    public boolean isOutOfStockNotificationEnabled() {

        return getBoolean(
                SettingKey.OUT_OF_STOCK_NOTIFICATION_ENABLED
        );
    }


    // ==========================================
    // 17. PRODUCT CONFIGURATION
    // ==========================================

    public boolean isProductDiscountEnabled() {

        return getBoolean(
                SettingKey.PRODUCT_DISCOUNT_ENABLED
        );
    }

    public BigDecimal getMaxProductDiscountPercentage() {

        return getDecimal(
                SettingKey.MAX_PRODUCT_DISCOUNT_PERCENTAGE
        );
    }

    public int getMaxProductImages() {

        return getInteger(
                SettingKey.MAX_PRODUCT_IMAGES
        );
    }

    public int getMaxImageUploadSizeMb() {

        return getInteger(
                SettingKey.MAX_IMAGE_UPLOAD_SIZE_MB
        );
    }

    public long getMaxImageUploadSizeBytes() {

        return (long) getMaxImageUploadSizeMb()
                * 1024L
                * 1024L;
    }

    public BigDecimal getMinimumProductPrice() {

        return getDecimal(
                SettingKey.MINIMUM_PRODUCT_PRICE
        );
    }


    // ==========================================
    // 18. CART CONFIGURATION
    // ==========================================

    public int getMaxCartItems() {

        return getInteger(
                SettingKey.MAX_CART_ITEMS
        );
    }

    public int getMaxQuantityPerItem() {

        return getInteger(
                SettingKey.MAX_QUANTITY_PER_ITEM
        );
    }

    public boolean isCouponEnabled() {

        return getBoolean(
                SettingKey.COUPON_ENABLED
        );
    }

    public boolean isCheckoutEnabled() {

        return getBoolean(
                SettingKey.CHECKOUT_ENABLED
        );
    }


    // ==========================================
    // 19. CHECK CHECKOUT CONFIGURATION
    // ==========================================

    public boolean isCheckoutAllowedByConfiguration() {

        return isCheckoutEnabled()
                && !isMaintenanceMode()
                && !getConfiguredPaymentMethods().isEmpty();
    }


    // ==========================================
    // 20. GET IMMUTABLE CONFIGURATION MAP
    // ==========================================

    public Map<SettingKey, String> getAllSettings() {

        return settings;
    }


    // ==========================================
    // 21. GET PUBLIC CONFIGURATION MAP
    // ==========================================

    public Map<SettingKey, String> getPublicSettings() {

        Map<SettingKey, String> publicSettings =
                new EnumMap<>(SettingKey.class);

        for (SettingKey key : SettingKey.values()) {

            if (key.isPublicVisible()) {

                publicSettings.put(
                        key,
                        getValue(key)
                );
            }
        }

        return Collections.unmodifiableMap(
                publicSettings
        );
    }
}