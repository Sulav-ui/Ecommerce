package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;

@Service
public class ShippingCalculationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO_AMOUNT =
            new BigDecimal("0.00");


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
    // 3. NORMALIZE MONETARY AMOUNT
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount
    ) {

        if (amount == null) {

            throw new IllegalArgumentException(
                    "Monetary amount is required"
            );
        }

        return amount.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }


    // ==========================================
    // 4. VALIDATE ORDER SUBTOTAL
    // ==========================================

    private void validateSubtotal(
            BigDecimal subtotal
    ) {

        if (subtotal == null) {

            throw new IllegalArgumentException(
                    "Order subtotal is required"
            );
        }

        if (subtotal.signum() < 0) {

            throw new IllegalArgumentException(
                    "Order subtotal cannot be negative"
            );
        }
    }


    // ==========================================
    // 5. VALIDATE COUPON DISCOUNT
    // ==========================================

    private void validateDiscount(
            BigDecimal subtotal,
            BigDecimal discountAmount
    ) {

        if (discountAmount == null) {

            throw new IllegalArgumentException(
                    "Discount amount is required"
            );
        }

        if (discountAmount.signum() < 0) {

            throw new IllegalArgumentException(
                    "Discount amount cannot be negative"
            );
        }

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Discount amount cannot exceed order subtotal"
            );
        }
    }


    // ==========================================
    // 6. CALCULATE SHIPPING ELIGIBLE AMOUNT
    // ==========================================

    public BigDecimal calculateEligibleAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount
    ) {

        validateSubtotal(subtotal);

        validateDiscount(
                subtotal,
                discountAmount
        );

        BigDecimal eligibleAmount =
                subtotal.subtract(discountAmount);

        return normalizeMoney(eligibleAmount);
    }


    // ==========================================
    // 7. CHECK SHIPPING ENABLED
    // ==========================================

    public boolean isShippingEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isShippingEnabled();
    }


    // ==========================================
    // 8. CHECK FREE SHIPPING ENABLED
    // ==========================================

    public boolean isFreeShippingEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isShippingEnabled()
                && settings.isFreeShippingEnabled();
    }


    // ==========================================
    // 9. GET DEFAULT SHIPPING CHARGE
    // ==========================================

    public BigDecimal getDefaultShippingCharge(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (!settings.isShippingEnabled()) {

            return ZERO_AMOUNT;
        }

        return normalizeMoney(
                settings.getDefaultShippingCharge()
        );
    }


    // ==========================================
    // 10. GET FREE SHIPPING THRESHOLD
    // ==========================================

    public BigDecimal getFreeShippingThreshold(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return normalizeMoney(
                settings.getFreeShippingThreshold()
        );
    }


    // ==========================================
    // 11. CHECK FREE SHIPPING ELIGIBILITY
    // ==========================================

    public boolean isEligibleForFreeShipping(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal eligibleAmount =
                calculateEligibleAmount(
                        subtotal,
                        discountAmount
                );

        if (!isFreeShippingEnabled(settings)) {

            return false;
        }

        BigDecimal threshold =
                getFreeShippingThreshold(settings);

        return eligibleAmount.compareTo(threshold) >= 0;
    }


    // ==========================================
    // 12. CALCULATE SHIPPING CHARGE
    // ==========================================

    public BigDecimal calculateShippingCharge(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal eligibleAmount =
                calculateEligibleAmount(
                        subtotal,
                        discountAmount
                );

        if (!settings.isShippingEnabled()) {

            return ZERO_AMOUNT;
        }

        if (settings.isFreeShippingEnabled()) {

            BigDecimal threshold =
                    getFreeShippingThreshold(settings);

            if (eligibleAmount.compareTo(threshold) >= 0) {

                return ZERO_AMOUNT;
            }
        }

        return getDefaultShippingCharge(settings);
    }


    // ==========================================
    // 13. CALCULATE SHIPPING WITHOUT COUPON
    // ==========================================

    public BigDecimal calculateShippingCharge(
            BigDecimal subtotal,
            ApplicationSettingSnapshot settings
    ) {

        return calculateShippingCharge(
                subtotal,
                ZERO_AMOUNT,
                settings
        );
    }


    // ==========================================
    // 14. CALCULATE REMAINING FREE SHIPPING AMOUNT
    // ==========================================

    public BigDecimal calculateRemainingForFreeShipping(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal eligibleAmount =
                calculateEligibleAmount(
                        subtotal,
                        discountAmount
                );

        if (!isFreeShippingEnabled(settings)) {

            return ZERO_AMOUNT;
        }

        BigDecimal threshold =
                getFreeShippingThreshold(settings);

        BigDecimal remainingAmount =
                threshold.subtract(eligibleAmount);

        if (remainingAmount.signum() <= 0) {

            return ZERO_AMOUNT;
        }

        return normalizeMoney(remainingAmount);
    }


    // ==========================================
    // 15. CALCULATE SHIPPING SAVINGS
    // ==========================================

    public BigDecimal calculateShippingSavings(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            ApplicationSettingSnapshot settings
    ) {

        if (!isEligibleForFreeShipping(
                subtotal,
                discountAmount,
                settings
        )) {

            return ZERO_AMOUNT;
        }

        return getDefaultShippingCharge(settings);
    }
}