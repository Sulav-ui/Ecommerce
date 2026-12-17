package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;

@Service
public class TaxCalculationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final BigDecimal ZERO_AMOUNT =
            new BigDecimal("0.00");

    private static final BigDecimal ONE_HUNDRED =
            new BigDecimal("100.00");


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
    // 5. VALIDATE DISCOUNT AMOUNT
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
    // 6. VALIDATE SHIPPING CHARGE
    // ==========================================

    private void validateShippingCharge(
            BigDecimal shippingCharge
    ) {

        if (shippingCharge == null) {

            throw new IllegalArgumentException(
                    "Shipping charge is required"
            );
        }

        if (shippingCharge.signum() < 0) {

            throw new IllegalArgumentException(
                    "Shipping charge cannot be negative"
            );
        }
    }


    // ==========================================
    // 7. VALIDATE TAX PERCENTAGE
    // ==========================================

    private void validateTaxPercentage(
            BigDecimal taxPercentage
    ) {

        if (taxPercentage == null) {

            throw new IllegalStateException(
                    "Tax percentage is not configured"
            );
        }

        if (taxPercentage.signum() < 0
                || taxPercentage.compareTo(
                        ONE_HUNDRED
                ) > 0) {

            throw new IllegalStateException(
                    "Tax percentage must be between 0 and 100"
            );
        }
    }


    // ==========================================
    // 8. CHECK TAX ENABLED
    // ==========================================

    public boolean isTaxEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isTaxEnabled();
    }


    // ==========================================
    // 9. CHECK TAX ON SHIPPING ENABLED
    // ==========================================

    public boolean isTaxOnShippingEnabled(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        return settings.isTaxEnabled()
                && settings.isShippingEnabled()
                && settings.isTaxOnShipping();
    }


    // ==========================================
    // 10. GET CONFIGURED TAX PERCENTAGE
    // ==========================================

    public BigDecimal getTaxPercentage(
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        if (!settings.isTaxEnabled()) {

            return ZERO_AMOUNT;
        }

        BigDecimal taxPercentage =
                settings.getDefaultTaxPercentage();

        validateTaxPercentage(taxPercentage);

        return normalizeMoney(taxPercentage);
    }


    // ==========================================
    // 11. CALCULATE TAXABLE MERCHANDISE AMOUNT
    // ==========================================

    public BigDecimal calculateTaxableMerchandiseAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount
    ) {

        validateSubtotal(subtotal);

        validateDiscount(
                subtotal,
                discountAmount
        );

        BigDecimal taxableAmount =
                subtotal.subtract(discountAmount);

        return normalizeMoney(taxableAmount);
    }


    // ==========================================
    // 12. CALCULATE TAXABLE SHIPPING AMOUNT
    // ==========================================

    public BigDecimal calculateTaxableShippingAmount(
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        validateShippingCharge(shippingCharge);

        if (!isTaxOnShippingEnabled(settings)) {

            return ZERO_AMOUNT;
        }

        return normalizeMoney(shippingCharge);
    }


    // ==========================================
    // 13. CALCULATE TOTAL TAXABLE AMOUNT
    // ==========================================

    public BigDecimal calculateTaxableAmount(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal merchandiseAmount =
                calculateTaxableMerchandiseAmount(
                        subtotal,
                        discountAmount
                );

        BigDecimal taxableShipping =
                calculateTaxableShippingAmount(
                        shippingCharge,
                        settings
                );

        if (!settings.isTaxEnabled()) {

            return ZERO_AMOUNT;
        }

        BigDecimal taxableAmount =
                merchandiseAmount.add(taxableShipping);

        return normalizeMoney(taxableAmount);
    }


    // ==========================================
    // 14. CALCULATE TAX FROM TAXABLE AMOUNT
    // ==========================================

    private BigDecimal calculateTaxFromAmount(
            BigDecimal taxableAmount,
            BigDecimal taxPercentage
    ) {

        validateSubtotal(taxableAmount);

        validateTaxPercentage(taxPercentage);

        if (taxableAmount.signum() == 0
                || taxPercentage.signum() == 0) {

            return ZERO_AMOUNT;
        }

        return taxableAmount

                .multiply(taxPercentage)

                .divide(
                        ONE_HUNDRED,
                        2,
                        RoundingMode.HALF_UP
                );
    }


    // ==========================================
    // 15. CALCULATE TOTAL ORDER TAX
    // ==========================================

    public BigDecimal calculateTax(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings
    ) {

        validateSettings(settings);

        BigDecimal taxableAmount =
                calculateTaxableAmount(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        settings
                );

        BigDecimal taxPercentage =
                getTaxPercentage(settings);

        return calculateTaxFromAmount(
                taxableAmount,
                taxPercentage
        );
    }


    // ==========================================
    // 16. CALCULATE TAX WITHOUT COUPON
    // ==========================================

    public BigDecimal calculateTax(
            BigDecimal subtotal,
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings
    ) {

        return calculateTax(
                subtotal,
                ZERO_AMOUNT,
                shippingCharge,
                settings
        );
    }


    // ==========================================
    // 17. CALCULATE TAX WITHOUT SHIPPING
    // ==========================================

    public BigDecimal calculateMerchandiseTax(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            ApplicationSettingSnapshot settings
    ) {

        return calculateTax(
                subtotal,
                discountAmount,
                ZERO_AMOUNT,
                settings
        );
    }


    // ==========================================
    // 18. CALCULATE FINAL AMOUNT INCLUDING TAX
    // ==========================================

    public BigDecimal calculateTotalIncludingTax(
            BigDecimal subtotal,
            BigDecimal discountAmount,
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings
    ) {

        BigDecimal taxAmount =
                calculateTax(
                        subtotal,
                        discountAmount,
                        shippingCharge,
                        settings
                );

        BigDecimal totalAmount = subtotal

                .subtract(discountAmount)

                .add(shippingCharge)

                .add(taxAmount);

        return normalizeMoney(totalAmount);
    }
}