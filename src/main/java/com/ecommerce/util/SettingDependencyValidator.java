package com.ecommerce.util;

import java.math.BigDecimal;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.ecommerce.enums.SettingKey;
import com.ecommerce.exception.InvalidSettingValueException;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SettingDependencyValidator {

    private final ApplicationSettingValidator settingValidator;


    // ==========================================
    // 1. VALIDATE ALL CONFIGURATION DEPENDENCIES
    // ==========================================

    public void validateDependencies(
            Map<SettingKey, String> settings
    ) {

        validateConfigurationCompleteness(settings);

        validateIndividualSettings(settings);

        validatePaymentConfiguration(settings);

        validateShippingConfiguration(settings);

        validateTaxConfiguration(settings);

        validateProductConfiguration(settings);

        validateInventoryConfiguration(settings);

        validateCartConfiguration(settings);
    }


    // ==========================================
    // 2. VALIDATE CONFIGURATION COMPLETENESS
    // ==========================================

    private void validateConfigurationCompleteness(
            Map<SettingKey, String> settings
    ) {

        if (settings == null || settings.isEmpty()) {

            throw new IllegalStateException(
                    "Application configuration is missing"
            );
        }

        for (SettingKey key : SettingKey.values()) {

            if (!settings.containsKey(key)
                    || settings.get(key) == null) {

                throw new IllegalStateException(
                        "Required application setting is missing: "
                                + key
                );
            }
        }
    }


    // ==========================================
    // 3. VALIDATE INDIVIDUAL SETTINGS
    // ==========================================

    private void validateIndividualSettings(
            Map<SettingKey, String> settings
    ) {

        for (SettingKey key : SettingKey.values()) {

            settingValidator.validateAndNormalize(
                    key,
                    settings.get(key)
            );
        }
    }


    // ==========================================
    // 4. GET BOOLEAN VALUE
    // ==========================================

    private boolean getBoolean(
            Map<SettingKey, String> settings,
            SettingKey key
    ) {

        return settingValidator.toBoolean(
                key,
                settings.get(key)
        );
    }


    // ==========================================
    // 5. GET INTEGER VALUE
    // ==========================================

    private int getInteger(
            Map<SettingKey, String> settings,
            SettingKey key
    ) {

        return settingValidator.toInteger(
                key,
                settings.get(key)
        );
    }


    // ==========================================
    // 6. GET DECIMAL VALUE
    // ==========================================

    private BigDecimal getDecimal(
            Map<SettingKey, String> settings,
            SettingKey key
    ) {

        return settingValidator.toDecimal(
                key,
                settings.get(key)
        );
    }


    // ==========================================
    // 7. VALIDATE PAYMENT CONFIGURATION
    // ==========================================

    private void validatePaymentConfiguration(
            Map<SettingKey, String> settings
    ) {

        BigDecimal minimumOrderAmount = getDecimal(
                settings,
                SettingKey.MINIMUM_ORDER_AMOUNT
        );

        BigDecimal maximumOrderAmount = getDecimal(
                settings,
                SettingKey.MAXIMUM_ORDER_AMOUNT
        );

        if (minimumOrderAmount.compareTo(
                maximumOrderAmount
        ) > 0) {

            throw new InvalidSettingValueException(
                    "Minimum order amount cannot exceed "
                            + "maximum order amount"
            );
        }

        boolean checkoutEnabled = getBoolean(
                settings,
                SettingKey.CHECKOUT_ENABLED
        );

        boolean creditCardEnabled = getBoolean(
                settings,
                SettingKey.CREDIT_CARD_ENABLED
        );

        boolean debitCardEnabled = getBoolean(
                settings,
                SettingKey.DEBIT_CARD_ENABLED
        );

        if (checkoutEnabled
                && !creditCardEnabled
                && !debitCardEnabled) {

            throw new InvalidSettingValueException(
                    "At least one implemented payment method "
                            + "must be enabled when checkout is enabled"
            );
        }
    }


    // ==========================================
    // 8. VALIDATE SHIPPING CONFIGURATION
    // ==========================================

    private void validateShippingConfiguration(
            Map<SettingKey, String> settings
    ) {

        boolean shippingEnabled = getBoolean(
                settings,
                SettingKey.SHIPPING_ENABLED
        );

        boolean freeShippingEnabled = getBoolean(
                settings,
                SettingKey.FREE_SHIPPING_ENABLED
        );

        if (!shippingEnabled) {

            return;
        }

        BigDecimal shippingCharge = getDecimal(
                settings,
                SettingKey.DEFAULT_SHIPPING_CHARGE
        );

        BigDecimal maximumOrderAmount = getDecimal(
                settings,
                SettingKey.MAXIMUM_ORDER_AMOUNT
        );

        if (shippingCharge.compareTo(
                maximumOrderAmount
        ) >= 0) {

            throw new InvalidSettingValueException(
                    "Default shipping charge must be less "
                            + "than the maximum order amount"
            );
        }

        if (freeShippingEnabled) {

            BigDecimal freeShippingThreshold = getDecimal(
                    settings,
                    SettingKey.FREE_SHIPPING_THRESHOLD
            );

            if (freeShippingThreshold.compareTo(
                    maximumOrderAmount
            ) > 0) {

                throw new InvalidSettingValueException(
                        "Free shipping threshold cannot exceed "
                                + "the maximum order amount"
                );
            }
        }
    }


    // ==========================================
    // 9. VALIDATE TAX CONFIGURATION
    // ==========================================

    private void validateTaxConfiguration(
            Map<SettingKey, String> settings
    ) {

        boolean taxEnabled = getBoolean(
                settings,
                SettingKey.TAX_ENABLED
        );

        boolean taxOnShipping = getBoolean(
                settings,
                SettingKey.TAX_ON_SHIPPING
        );

        boolean shippingEnabled = getBoolean(
                settings,
                SettingKey.SHIPPING_ENABLED
        );

        if (taxEnabled
                && taxOnShipping
                && !shippingEnabled) {

            throw new InvalidSettingValueException(
                    "Shipping must be enabled before "
                            + "tax can be applied to shipping charges"
            );
        }
    }


    // ==========================================
    // 10. VALIDATE PRODUCT CONFIGURATION
    // ==========================================

    private void validateProductConfiguration(
            Map<SettingKey, String> settings
    ) {

        boolean productDiscountEnabled = getBoolean(
                settings,
                SettingKey.PRODUCT_DISCOUNT_ENABLED
        );

        BigDecimal maximumDiscount = getDecimal(
                settings,
                SettingKey.MAX_PRODUCT_DISCOUNT_PERCENTAGE
        );

        if (productDiscountEnabled
                && maximumDiscount.signum() <= 0) {

            throw new InvalidSettingValueException(
                    "Maximum product discount percentage must "
                            + "be greater than zero when discounts "
                            + "are enabled"
            );
        }
    }


    // ==========================================
    // 11. VALIDATE INVENTORY CONFIGURATION
    // ==========================================

    private void validateInventoryConfiguration(
            Map<SettingKey, String> settings
    ) {

        boolean checkoutEnabled = getBoolean(
                settings,
                SettingKey.CHECKOUT_ENABLED
        );

        int reservationMinutes = getInteger(
                settings,
                SettingKey.STOCK_RESERVATION_MINUTES
        );

        if (checkoutEnabled && reservationMinutes <= 0) {

            throw new InvalidSettingValueException(
                    "Stock reservation duration must be "
                            + "greater than zero when checkout is enabled"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE CART CONFIGURATION
    // ==========================================

    private void validateCartConfiguration(
            Map<SettingKey, String> settings
    ) {

        int maximumCartItems = getInteger(
                settings,
                SettingKey.MAX_CART_ITEMS
        );

        int maximumQuantityPerItem = getInteger(
                settings,
                SettingKey.MAX_QUANTITY_PER_ITEM
        );

        long maximumTotalQuantity =
                (long) maximumCartItems
                        * maximumQuantityPerItem;

        if (maximumTotalQuantity > 100000L) {

            throw new InvalidSettingValueException(
                    "Maximum possible cart quantity "
                            + "cannot exceed 100000 units"
            );
        }
    }
}