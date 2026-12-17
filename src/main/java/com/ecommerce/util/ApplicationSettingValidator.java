package com.ecommerce.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.Locale;

import org.springframework.stereotype.Component;

import com.ecommerce.enums.SettingKey;
import com.ecommerce.exception.InvalidSettingValueException;

@Component
public class ApplicationSettingValidator {

    // ==========================================
    // 1. APPLICATION LIMITS
    // ==========================================

    private static final BigDecimal MINIMUM_PAYMENT_AMOUNT =
            new BigDecimal("0.50");

    private static final BigDecimal MAXIMUM_PAYMENT_AMOUNT =
            new BigDecimal("999999.99");

    private static final BigDecimal MINIMUM_PRODUCT_PRICE =
            new BigDecimal("0.01");

    private static final BigDecimal MAXIMUM_PRODUCT_PRICE =
            new BigDecimal("9999999999.99");

    private static final BigDecimal MAXIMUM_DISCOUNT_PERCENTAGE =
            new BigDecimal("90.00");

    private static final BigDecimal MAXIMUM_TAX_PERCENTAGE =
            new BigDecimal("100.00");

    private static final BigDecimal MAXIMUM_SHIPPING_CHARGE =
            new BigDecimal("999.99");


    // ==========================================
    // 2. VALIDATE AND NORMALIZE SETTING
    // ==========================================

    public String validateAndNormalize(
            SettingKey key,
            String value
    ) {

        validateKey(key);

        String normalizedValue =
                normalizeByDataType(key, value);

        validateBusinessRules(key, normalizedValue);

        return normalizedValue;
    }


    // ==========================================
    // 3. VALIDATE SETTING KEY
    // ==========================================

    private void validateKey(SettingKey key) {

        if (key == null) {

            throw new InvalidSettingValueException(
                    "Setting key is required"
            );
        }
    }


    // ==========================================
    // 4. VALIDATE EDITABLE SETTING
    // ==========================================

    public void validateEditable(SettingKey key) {

        validateKey(key);

        if (!key.isEditable()) {

            throw new InvalidSettingValueException(
                    key,
                    "This setting is protected and cannot be modified"
            );
        }
    }


    // ==========================================
    // 5. VALIDATE RAW VALUE
    // ==========================================

    private String validateRawValue(
            SettingKey key,
            String value
    ) {

        if (value == null || value.isBlank()) {

            throw new InvalidSettingValueException(
                    key,
                    "Setting value is required"
            );
        }

        if (value.length() > 1000) {

            throw new InvalidSettingValueException(
                    key,
                    "Setting value cannot exceed 1000 characters"
            );
        }

        return value.strip();
    }


    // ==========================================
    // 6. NORMALIZE BY DATA TYPE
    // ==========================================

    private String normalizeByDataType(
            SettingKey key,
            String value
    ) {

        String rawValue = validateRawValue(key, value);

        return switch (key.getDataType()) {

            case STRING ->
                    normalizeString(key, rawValue);

            case INTEGER ->
                    normalizeInteger(key, rawValue);

            case DECIMAL ->
                    normalizeDecimal(key, rawValue);

            case BOOLEAN ->
                    normalizeBoolean(key, rawValue);
        };
    }


    // ==========================================
    // 7. NORMALIZE STRING
    // ==========================================

    private String normalizeString(
            SettingKey key,
            String value
    ) {

        if (value.codePoints()
                .anyMatch(Character::isISOControl)) {

            throw new InvalidSettingValueException(
                    key,
                    "Control characters are not permitted"
            );
        }

        return value;
    }


    // ==========================================
    // 8. NORMALIZE INTEGER
    // ==========================================

    private String normalizeInteger(
            SettingKey key,
            String value
    ) {

        if (!value.matches("-?[0-9]+")) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must be a valid integer"
            );
        }

        try {

            return Integer.toString(
                    Integer.parseInt(value)
            );

        } catch (NumberFormatException exception) {

            throw new InvalidSettingValueException(
                    key,
                    "Integer value is outside the supported range"
            );
        }
    }


    // ==========================================
    // 9. NORMALIZE DECIMAL
    // ==========================================

    private String normalizeDecimal(
            SettingKey key,
            String value
    ) {

        if (!value.matches("-?[0-9]+(\\.[0-9]+)?")) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must be a valid decimal number"
            );
        }

        try {

            BigDecimal decimal = new BigDecimal(value);

            return decimal
                    .setScale(2, RoundingMode.UNNECESSARY)
                    .toPlainString();

        } catch (NumberFormatException |
                 ArithmeticException exception) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must have no more than two significant decimal places"
            );
        }
    }


    // ==========================================
    // 10. NORMALIZE BOOLEAN
    // ==========================================

    private String normalizeBoolean(
            SettingKey key,
            String value
    ) {

        String normalizedValue =
                value.toLowerCase(Locale.ROOT);

        if (!"true".equals(normalizedValue)
                && !"false".equals(normalizedValue)) {

            throw new InvalidSettingValueException(
                    key,
                    "Boolean value must be true or false"
            );
        }

        return normalizedValue;
    }


    // ==========================================
    // 11. VALIDATE INTEGER RANGE
    // ==========================================

    private void validateIntegerRange(
            SettingKey key,
            String value,
            int minimum,
            int maximum
    ) {

        int integerValue = Integer.parseInt(value);

        if (integerValue < minimum
                || integerValue > maximum) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must be between "
                            + minimum
                            + " and "
                            + maximum
            );
        }
    }


    // ==========================================
    // 12. VALIDATE DECIMAL RANGE
    // ==========================================

    private void validateDecimalRange(
            SettingKey key,
            String value,
            BigDecimal minimum,
            BigDecimal maximum
    ) {

        BigDecimal decimalValue =
                new BigDecimal(value);

        if (decimalValue.compareTo(minimum) < 0
                || decimalValue.compareTo(maximum) > 0) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must be between "
                            + minimum.toPlainString()
                            + " and "
                            + maximum.toPlainString()
            );
        }
    }


    // ==========================================
    // 13. VALIDATE STRING LENGTH
    // ==========================================

    private void validateStringLength(
            SettingKey key,
            String value,
            int minimum,
            int maximum
    ) {

        if (value.length() < minimum
                || value.length() > maximum) {

            throw new InvalidSettingValueException(
                    key,
                    "Value must contain between "
                            + minimum
                            + " and "
                            + maximum
                            + " characters"
            );
        }
    }


    // ==========================================
    // 14. VALIDATE STORE CURRENCY
    // ==========================================

    private void validateCurrency(
            SettingKey key,
            String value
    ) {

        if (!"USD".equals(value)) {

            throw new InvalidSettingValueException(
                    key,
                    "Only USD currency is currently supported"
            );
        }
    }


    // ==========================================
    // 15. VALIDATE STORE TIMEZONE
    // ==========================================

    private void validateTimezone(
            SettingKey key,
            String value
    ) {

        try {

            ZoneId.of(value);

        } catch (java.time.DateTimeException exception) {

            throw new InvalidSettingValueException(
                    key,
                    "Invalid timezone"
            );
        }

        if (!"UTC".equals(value)) {

            throw new InvalidSettingValueException(
                    key,
                    "Only UTC is currently supported as the store timezone"
            );
        }
    }


    // ==========================================
    // 16. VALIDATE UNSUPPORTED PAYMENT METHODS
    // ==========================================

    private void validateUnsupportedPaymentMethod(
            SettingKey key,
            String value
    ) {

        if ("true".equals(value)) {

            throw new InvalidSettingValueException(
                    key,
                    "This payment method is not currently implemented"
            );
        }
    }


    // ==========================================
    // 17. VALIDATE BUSINESS RULES
    // ==========================================

    private void validateBusinessRules(
            SettingKey key,
            String value
    ) {

        switch (key) {

            // ----------------------------------
            // GENERAL CONFIGURATION
            // ----------------------------------

            case STORE_NAME ->
                    validateStringLength(
                            key, value, 1, 100
                    );

            case STORE_CURRENCY ->
                    validateCurrency(key, value);

            case STORE_TIMEZONE ->
                    validateTimezone(key, value);


            // ----------------------------------
            // SHIPPING CONFIGURATION
            // ----------------------------------

            case DEFAULT_SHIPPING_CHARGE ->
                    validateDecimalRange(
                            key,
                            value,
                            BigDecimal.ZERO,
                            MAXIMUM_SHIPPING_CHARGE
                    );

            case FREE_SHIPPING_THRESHOLD ->
                    validateDecimalRange(
                            key,
                            value,
                            BigDecimal.ZERO,
                            MAXIMUM_PAYMENT_AMOUNT
                    );


            // ----------------------------------
            // TAX CONFIGURATION
            // ----------------------------------

            case DEFAULT_TAX_PERCENTAGE ->
                    validateDecimalRange(
                            key,
                            value,
                            BigDecimal.ZERO,
                            MAXIMUM_TAX_PERCENTAGE
                    );


            // ----------------------------------
            // PAYMENT CONFIGURATION
            // ----------------------------------

            case MINIMUM_ORDER_AMOUNT,
                 MAXIMUM_ORDER_AMOUNT ->

                    validateDecimalRange(
                            key,
                            value,
                            MINIMUM_PAYMENT_AMOUNT,
                            MAXIMUM_PAYMENT_AMOUNT
                    );

            case CASH_ON_DELIVERY_ENABLED,
                 UPI_ENABLED,
                 WALLET_ENABLED,
                 NET_BANKING_ENABLED ->

                    validateUnsupportedPaymentMethod(
                            key, value
                    );


            // ----------------------------------
            // INVENTORY CONFIGURATION
            // ----------------------------------

            case DEFAULT_LOW_STOCK_THRESHOLD ->
                    validateIntegerRange(
                            key, value, 0, 10000
                    );

            case STOCK_RESERVATION_MINUTES ->
                    validateIntegerRange(
                            key, value, 5, 120
                    );


            // ----------------------------------
            // PRODUCT CONFIGURATION
            // ----------------------------------

            case MAX_PRODUCT_DISCOUNT_PERCENTAGE ->
                    validateDecimalRange(
                            key,
                            value,
                            BigDecimal.ZERO,
                            MAXIMUM_DISCOUNT_PERCENTAGE
                    );

            case MAX_PRODUCT_IMAGES ->
                    validateIntegerRange(
                            key, value, 1, 10
                    );

            case MAX_IMAGE_UPLOAD_SIZE_MB ->
                    validateIntegerRange(
                            key, value, 1, 5
                    );

            case MINIMUM_PRODUCT_PRICE ->
                    validateDecimalRange(
                            key,
                            value,
                            MINIMUM_PRODUCT_PRICE,
                            MAXIMUM_PRODUCT_PRICE
                    );


            // ----------------------------------
            // CART CONFIGURATION
            // ----------------------------------

            case MAX_CART_ITEMS ->
                    validateIntegerRange(
                            key, value, 1, 100
                    );

            case MAX_QUANTITY_PER_ITEM ->
                    validateIntegerRange(
                            key, value, 1, 1000
                    );


            // ----------------------------------
            // BOOLEAN CONFIGURATION
            // ----------------------------------

            case MAINTENANCE_MODE,
                 SHIPPING_ENABLED,
                 FREE_SHIPPING_ENABLED,
                 TAX_ENABLED,
                 TAX_ON_SHIPPING,
                 CREDIT_CARD_ENABLED,
                 DEBIT_CARD_ENABLED,
                 LOW_STOCK_NOTIFICATION_ENABLED,
                 OUT_OF_STOCK_NOTIFICATION_ENABLED,
                 PRODUCT_DISCOUNT_ENABLED,
                 COUPON_ENABLED,
                 CHECKOUT_ENABLED -> {

                // Already validated by normalizeBoolean().
            }
        }
    }


    // ==========================================
    // 18. VALIDATE EXPECTED DATA TYPE
    // ==========================================

    private void validateExpectedDataType(
            SettingKey key,
            com.ecommerce.enums.SettingDataType expectedType
    ) {

        validateKey(key);

        if (key.getDataType() != expectedType) {

            throw new InvalidSettingValueException(
                    key,
                    "Expected data type "
                            + expectedType
                            + " but found "
                            + key.getDataType()
            );
        }
    }


    // ==========================================
    // 19. CONVERT TO STRING
    // ==========================================

    public String toStringValue(
            SettingKey key,
            String value
    ) {

        validateExpectedDataType(
                key,
                com.ecommerce.enums.SettingDataType.STRING
        );

        return validateAndNormalize(key, value);
    }


    // ==========================================
    // 20. CONVERT TO INTEGER
    // ==========================================

    public Integer toInteger(
            SettingKey key,
            String value
    ) {

        validateExpectedDataType(
                key,
                com.ecommerce.enums.SettingDataType.INTEGER
        );

        return Integer.valueOf(
                validateAndNormalize(key, value)
        );
    }


    // ==========================================
    // 21. CONVERT TO DECIMAL
    // ==========================================

    public BigDecimal toDecimal(
            SettingKey key,
            String value
    ) {

        validateExpectedDataType(
                key,
                com.ecommerce.enums.SettingDataType.DECIMAL
        );

        return new BigDecimal(
                validateAndNormalize(key, value)
        );
    }


    // ==========================================
    // 22. CONVERT TO BOOLEAN
    // ==========================================

    public Boolean toBoolean(
            SettingKey key,
            String value
    ) {

        validateExpectedDataType(
                key,
                com.ecommerce.enums.SettingDataType.BOOLEAN
        );

        return Boolean.valueOf(
                validateAndNormalize(key, value)
        );
    }


    // ==========================================
    // 23. VALIDATE DEFAULT VALUE
    // ==========================================

    public String validateDefaultValue(
            SettingKey key
    ) {

        validateKey(key);

        return validateAndNormalize(
                key,
                key.getDefaultValue()
        );
    }
}