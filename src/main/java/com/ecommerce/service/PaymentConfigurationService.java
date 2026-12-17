package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.exception.InvalidPaymentMethodException;

@Service
public class PaymentConfigurationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final String SUPPORTED_CURRENCY =
            "USD";

    private static final BigDecimal GATEWAY_MINIMUM_AMOUNT =
            new BigDecimal("0.50");

    private static final BigDecimal GATEWAY_MAXIMUM_AMOUNT =
            new BigDecimal("999999.99");


    // ==========================================
    // 2. PAYMENT GATEWAY CONFIGURATION
    // ==========================================

    @Value("${stripe.enabled:false}")
    private boolean stripeEnabled;


    // ==========================================
    // 3. VALIDATE CONFIGURATION SNAPSHOT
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
    // 4. NORMALIZE MONETARY AMOUNT
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount
    ) {

        if (amount == null) {

            throw new IllegalArgumentException(
                    "Payment amount is required"
            );
        }

        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 5. CHECK PAYMENT GATEWAY ENABLED
    // ==========================================

    public boolean isPaymentGatewayEnabled() {

        return stripeEnabled;
    }


    // ==========================================
    // 6. GET SUPPORTED PAYMENT METHODS
    // ==========================================

    public List<PaymentMethod> getSupportedPaymentMethods(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (!stripeEnabled) {

            return List.of();
        }

        return settings.getConfiguredPaymentMethods()

                .stream()

                .filter(method ->
                        method == PaymentMethod.CREDIT_CARD
                        || method == PaymentMethod.DEBIT_CARD
                )

                .distinct()

                .toList();
    }


    // ==========================================
    // 7. CHECK PAYMENT METHOD AVAILABILITY
    // ==========================================

    public boolean isPaymentMethodAvailable(
            PaymentMethod paymentMethod,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (paymentMethod == null) {

            return false;
        }

        return getSupportedPaymentMethods(settings)

                .contains(paymentMethod);
    }


    // ==========================================
    // 8. VALIDATE PAYMENT METHOD
    // ==========================================

    public void validatePaymentMethod(
            PaymentMethod paymentMethod,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (paymentMethod == null) {

            throw new InvalidPaymentMethodException(
                    "Payment method is required"
            );
        }

        if (!isPaymentMethodAvailable(
                paymentMethod,
                settings
        )) {

            throw new InvalidPaymentMethodException(
                    "Payment method is currently unavailable: "
                            + paymentMethod
            );
        }
    }


    // ==========================================
    // 9. CHECK MAINTENANCE MODE
    // ==========================================

    public boolean isMaintenanceMode(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isMaintenanceMode();
    }


    // ==========================================
    // 10. CHECK CHECKOUT AVAILABILITY
    // ==========================================

    public boolean isCheckoutAvailable(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isCheckoutAllowedByConfiguration()

                && !getSupportedPaymentMethods(
                        settings
                ).isEmpty();
    }


    // ==========================================
    // 11. VALIDATE CHECKOUT AVAILABILITY
    // ==========================================

    public void validateCheckoutAvailability(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (settings.isMaintenanceMode()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Checkout is temporarily unavailable "
                            + "due to maintenance"
            );
        }

        if (!settings.isCheckoutAllowedByConfiguration()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Checkout is currently disabled"
            );
        }

        if (!stripeEnabled) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment gateway is currently unavailable"
            );
        }

        if (getSupportedPaymentMethods(settings).isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "No payment methods are currently available"
            );
        }
    }


    // ==========================================
    // 12. GET MINIMUM ORDER AMOUNT
    // ==========================================

    public BigDecimal getMinimumOrderAmount(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal minimumAmount =
                normalizeMoney(
                        settings.getMinimumOrderAmount()
                );

        if (minimumAmount.compareTo(
                GATEWAY_MINIMUM_AMOUNT
        ) < 0) {

            throw new IllegalStateException(
                    "Configured minimum order amount is below "
                            + "the supported gateway minimum"
            );
        }

        return minimumAmount;
    }


    // ==========================================
    // 13. GET MAXIMUM ORDER AMOUNT
    // ==========================================

    public BigDecimal getMaximumOrderAmount(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal maximumAmount =
                normalizeMoney(
                        settings.getMaximumOrderAmount()
                );

        if (maximumAmount.signum() <= 0
                || maximumAmount.compareTo(
                        GATEWAY_MAXIMUM_AMOUNT
                ) > 0) {

            throw new IllegalStateException(
                    "Configured maximum order amount exceeds "
                            + "supported gateway limits"
            );
        }

        return maximumAmount;
    }


    // ==========================================
    // 14. VALIDATE CONFIGURED ORDER LIMITS
    // ==========================================

    public void validateOrderAmountLimits(
            ApplicationSettingSnapshot settings
    ) {

        BigDecimal minimumAmount =
                getMinimumOrderAmount(settings);

        BigDecimal maximumAmount =
                getMaximumOrderAmount(settings);

        if (minimumAmount.compareTo(
                maximumAmount
        ) > 0) {

            throw new IllegalStateException(
                    "Minimum order amount cannot exceed "
                            + "maximum order amount"
            );
        }
    }


    // ==========================================
    // 15. VALIDATE ORDER AMOUNT
    // ==========================================

    public void validateOrderAmount(
            BigDecimal totalAmount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        validateOrderAmountLimits(settings);

        if (totalAmount == null
                || totalAmount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Order amount must be greater than zero"
            );
        }

        BigDecimal normalizedAmount =
                normalizeMoney(totalAmount);

        if (normalizedAmount.compareTo(totalAmount) != 0) {

            throw new IllegalArgumentException(
                    "Order amount cannot contain "
                            + "fractional cents"
            );
        }

        BigDecimal minimumAmount =
                getMinimumOrderAmount(settings);

        BigDecimal maximumAmount =
                getMaximumOrderAmount(settings);

        if (normalizedAmount.compareTo(
                minimumAmount
        ) < 0) {

            throw new IllegalArgumentException(
                    "Order amount must be at least "
                            + minimumAmount.toPlainString()
                            + " "
                            + settings.getCurrency()
            );
        }

        if (normalizedAmount.compareTo(
                maximumAmount
        ) > 0) {

            throw new IllegalArgumentException(
                    "Order amount cannot exceed "
                            + maximumAmount.toPlainString()
                            + " "
                            + settings.getCurrency()
            );
        }
    }


    // ==========================================
    // 16. GET CONFIGURED CURRENCY
    // ==========================================

    public String getCurrency(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        String currency =
                settings.getCurrency();

        if (!SUPPORTED_CURRENCY.equals(currency)) {

            throw new IllegalStateException(
                    "Unsupported store currency: "
                            + currency
            );
        }

        return currency;
    }


    // ==========================================
    // 17. VALIDATE PAYMENT CURRENCY
    // ==========================================

    public void validateCurrency(
            String currency,
            ApplicationSettingSnapshot settings
    ) {

        String configuredCurrency =
                getCurrency(settings);

        if (currency == null
                || !configuredCurrency.equals(currency)) {

            throw new IllegalArgumentException(
                    "Payment currency must be "
                            + configuredCurrency
            );
        }
    }


    // ==========================================
    // 18. VALIDATE GATEWAY AMOUNT
    // ==========================================

    public void validateGatewayAmount(
            BigDecimal amount
    ) {

        if (amount == null
                || amount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Payment amount must be greater than zero"
            );
        }

        BigDecimal normalizedAmount =
                normalizeMoney(amount);

        if (normalizedAmount.compareTo(amount) != 0) {

            throw new IllegalArgumentException(
                    "Payment amount cannot contain "
                            + "fractional cents"
            );
        }

        if (normalizedAmount.compareTo(
                GATEWAY_MINIMUM_AMOUNT
        ) < 0) {

            throw new IllegalArgumentException(
                    "Payment amount is below "
                            + "the supported gateway minimum"
            );
        }

        if (normalizedAmount.compareTo(
                GATEWAY_MAXIMUM_AMOUNT
        ) > 0) {

            throw new IllegalArgumentException(
                    "Payment amount exceeds "
                            + "the supported gateway maximum"
            );
        }
    }


    // ==========================================
    // 19. CONVERT PAYMENT AMOUNT TO MINOR UNITS
    // ==========================================

    public long convertToMinorUnits(
            BigDecimal amount
    ) {

        validateGatewayAmount(amount);

        return amount

                .movePointRight(2)

                .longValueExact();
    }


    // ==========================================
    // 20. VALIDATE NEW CHECKOUT
    // ==========================================

    public void validateNewCheckout(
            PaymentMethod paymentMethod,
            BigDecimal totalAmount,
            String currency,
            ApplicationSettingSnapshot settings
    ) {

        validateCheckoutAvailability(settings);

        validatePaymentMethod(
                paymentMethod,
                settings
        );

        validateCurrency(
                currency,
                settings
        );

        validateOrderAmount(
                totalAmount,
                settings
        );

        validateGatewayAmount(totalAmount);
    }


    // ==========================================
    // 21. VALIDATE EXISTING ORDER PAYMENT
    // ==========================================

    public void validateExistingOrderPayment(
            PaymentMethod paymentMethod,
            BigDecimal persistedOrderAmount,
            String persistedCurrency
    ) {

        if (!stripeEnabled) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment gateway is currently unavailable"
            );
        }

        if (paymentMethod != PaymentMethod.CREDIT_CARD
                && paymentMethod != PaymentMethod.DEBIT_CARD) {

            throw new InvalidPaymentMethodException(
                    "Unsupported payment method for existing order"
            );
        }

        if (!SUPPORTED_CURRENCY.equals(
                persistedCurrency
        )) {

            throw new IllegalArgumentException(
                    "Unsupported payment currency"
            );
        }

        validateGatewayAmount(
                persistedOrderAmount
        );
    }
}