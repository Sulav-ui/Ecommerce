package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.ecommerce.dto.ApplicationSettingSnapshot;
import com.ecommerce.dto.CheckoutCouponResponse;
import com.ecommerce.dto.CheckoutItemResponse;
import com.ecommerce.dto.CheckoutPricingResponse;

@Service
public class CheckoutPricingService {

    private static final BigDecimal ZERO =
            new BigDecimal("0.00");

    private static final int MONEY_SCALE = 2;

    private final ShippingCalculationService
            shippingCalculationService;

    private final TaxCalculationService
            taxCalculationService;

    private final PaymentConfigurationService
            paymentConfigurationService;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public CheckoutPricingService(
            ShippingCalculationService shippingCalculationService,
            TaxCalculationService taxCalculationService,
            PaymentConfigurationService paymentConfigurationService) {

        this.shippingCalculationService =
                shippingCalculationService;

        this.taxCalculationService =
                taxCalculationService;

        this.paymentConfigurationService =
                paymentConfigurationService;
    }


    // ==========================================
    // 2. CALCULATE ORIGINAL SUBTOTAL
    // ==========================================

    public BigDecimal calculateOriginalSubtotal(
            List<CheckoutItemResponse> items) {

        validateItems(items);

        BigDecimal originalSubtotal = ZERO;

        for (CheckoutItemResponse item : items) {

            validateItemPricing(item);

            originalSubtotal =
                    originalSubtotal.add(
                            item.getOriginalSubtotal());
        }

        return normalizeMoney(originalSubtotal);
    }


    // ==========================================
    // 3. CALCULATE MERCHANDISE SUBTOTAL
    // ==========================================

    public BigDecimal calculateSubtotal(
            List<CheckoutItemResponse> items) {

        validateItems(items);

        BigDecimal subtotal = ZERO;

        for (CheckoutItemResponse item : items) {

            validateItemPricing(item);

            subtotal =
                    subtotal.add(item.getSubtotal());
        }

        return normalizeMoney(subtotal);
    }


    // ==========================================
    // 4. CALCULATE PRODUCT DISCOUNT
    // ==========================================

    public BigDecimal calculateProductDiscount(
            BigDecimal originalSubtotal,
            BigDecimal subtotal) {

        originalSubtotal =
                validateMoney(
                        originalSubtotal,
                        "Original subtotal");

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        if (subtotal.compareTo(originalSubtotal) > 0) {

            throw new IllegalArgumentException(
                    "Subtotal cannot exceed original subtotal");
        }

        return normalizeMoney(
                originalSubtotal.subtract(subtotal));
    }


    // ==========================================
    // 5. RESOLVE COUPON DISCOUNT
    // ==========================================

    public BigDecimal resolveCouponDiscount(
            CheckoutCouponResponse coupon,
            BigDecimal subtotal,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        // No coupon was requested.

        if (coupon == null
                || !coupon.isCouponRequested()) {

            return ZERO;
        }

        // Invalid or disabled coupons are not included
        // in the pricing calculation.

        if (!settings.isCouponEnabled()

                || !coupon.isCouponEnabled()

                || !coupon.isValid()

                || !coupon.isApplied()) {

            return ZERO;
        }

        normalizeCouponCode(coupon.getCouponCode());

        BigDecimal eligibleSubtotal =
                validateMoney(
                        coupon.getEligibleSubtotal(),
                        "Coupon eligible subtotal");

        if (eligibleSubtotal.compareTo(subtotal) != 0) {

            throw new IllegalArgumentException(
                    "Coupon subtotal does not match checkout subtotal");
        }

        BigDecimal discountAmount =
                validateMoney(
                        coupon.getDiscountAmount(),
                        "Coupon discount");

        if (discountAmount.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Applied coupon discount must be greater than zero");
        }

        if (discountAmount.compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Coupon discount cannot exceed merchandise subtotal");
        }

        return discountAmount;
    }


    // ==========================================
    // 6. CALCULATE DISCOUNTED SUBTOTAL
    // ==========================================

    public BigDecimal calculateDiscountedSubtotal(
            BigDecimal subtotal,
            BigDecimal couponDiscountAmount) {

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        couponDiscountAmount =
                validateMoney(
                        couponDiscountAmount,
                        "Coupon discount");

        if (couponDiscountAmount.compareTo(subtotal) > 0) {

            throw new IllegalArgumentException(
                    "Coupon discount cannot exceed subtotal");
        }

        return normalizeMoney(
                subtotal.subtract(couponDiscountAmount));
    }


    // ==========================================
    // 7. CALCULATE SHIPPING CHARGE
    // ==========================================

    public BigDecimal calculateShippingCharge(
            BigDecimal subtotal,
            BigDecimal couponDiscountAmount,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        couponDiscountAmount =
                validateMoney(
                        couponDiscountAmount,
                        "Coupon discount");

        calculateDiscountedSubtotal(
                subtotal,
                couponDiscountAmount);

        BigDecimal shippingCharge =
                shippingCalculationService
                        .calculateShippingCharge(
                                subtotal,
                                couponDiscountAmount,
                                settings);

        return validateMoney(
                shippingCharge,
                "Shipping charge");
    }


    // ==========================================
    // 8. CALCULATE TAX AMOUNT
    // ==========================================

    public BigDecimal calculateTaxAmount(
            BigDecimal subtotal,
            BigDecimal couponDiscountAmount,
            BigDecimal shippingCharge,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        couponDiscountAmount =
                validateMoney(
                        couponDiscountAmount,
                        "Coupon discount");

        shippingCharge =
                validateMoney(
                        shippingCharge,
                        "Shipping charge");

        calculateDiscountedSubtotal(
                subtotal,
                couponDiscountAmount);

        BigDecimal taxAmount =
                taxCalculationService.calculateTax(
                        subtotal,
                        couponDiscountAmount,
                        shippingCharge,
                        settings);

        return validateMoney(
                taxAmount,
                "Tax amount");
    }


    // ==========================================
    // 9. CALCULATE TOTAL DISCOUNT
    // ==========================================

    public BigDecimal calculateTotalDiscount(
            BigDecimal productDiscountAmount,
            BigDecimal couponDiscountAmount) {

        productDiscountAmount =
                validateMoney(
                        productDiscountAmount,
                        "Product discount");

        couponDiscountAmount =
                validateMoney(
                        couponDiscountAmount,
                        "Coupon discount");

        return normalizeMoney(
                productDiscountAmount.add(
                        couponDiscountAmount));
    }


    // ==========================================
    // 10. CALCULATE TOTAL SAVINGS
    // ==========================================

    public BigDecimal calculateTotalSavings(
            BigDecimal productDiscountAmount,
            BigDecimal couponDiscountAmount,
            BigDecimal shippingSavings) {

        shippingSavings =
                validateMoney(
                        shippingSavings,
                        "Shipping savings");

        BigDecimal totalDiscount =
                calculateTotalDiscount(
                        productDiscountAmount,
                        couponDiscountAmount);

        return normalizeMoney(
                totalDiscount.add(shippingSavings));
    }


    // ==========================================
    // 11. CALCULATE FINAL PAYABLE AMOUNT
    // ==========================================

    public BigDecimal calculateTotalAmount(
            BigDecimal discountedSubtotal,
            BigDecimal shippingCharge,
            BigDecimal taxAmount) {

        discountedSubtotal =
                validateMoney(
                        discountedSubtotal,
                        "Discounted subtotal");

        shippingCharge =
                validateMoney(
                        shippingCharge,
                        "Shipping charge");

        taxAmount =
                validateMoney(
                        taxAmount,
                        "Tax amount");

        return normalizeMoney(

                discountedSubtotal

                        .add(shippingCharge)

                        .add(taxAmount));
    }


    // ==========================================
    // 12. CREATE BASE PRICING RESPONSE
    // ==========================================

    private CheckoutPricingResponse createBaseResponse(
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        CheckoutPricingResponse response =
                new CheckoutPricingResponse();

        response.setCurrency(
                settings.getCurrency());

        response.setShippingEnabled(
                settings.isShippingEnabled());

        response.setStandardShippingCharge(

                settings.isShippingEnabled()

                        ? validateMoney(
                                settings.getDefaultShippingCharge(),
                                "Default shipping charge")

                        : ZERO);

        response.setFreeShippingEnabled(

                settings.isShippingEnabled()

                        && settings.isFreeShippingEnabled());

        response.setFreeShippingThreshold(
                settings.getFreeShippingThreshold());

        response.setTaxEnabled(
                settings.isTaxEnabled());

        response.setTaxOnShipping(

                settings.isTaxEnabled()

                        && settings.isTaxOnShipping());

        response.setTaxPercentage(

                settings.isTaxEnabled()

                        ? settings.getDefaultTaxPercentage()

                        : ZERO);

        response.setMinimumOrderAmount(
                paymentConfigurationService
                        .getMinimumOrderAmount(settings));

        response.setMaximumOrderAmount(
                paymentConfigurationService
                        .getMaximumOrderAmount(settings));

        response.setPricingComplete(false);

        response.setMinimumOrderAmountMet(false);

        response.setMaximumOrderAmountExceeded(false);

        return response;
    }


    // ==========================================
    // 13. CREATE EMPTY PRICING RESPONSE
    // ==========================================

    public CheckoutPricingResponse createEmptyPricing(
            ApplicationSettingSnapshot settings) {

        CheckoutPricingResponse response =
                createBaseResponse(settings);

        response.setOriginalSubtotal(ZERO);

        response.setProductDiscountAmount(ZERO);

        response.setSubtotal(ZERO);

        response.setCouponDiscountAmount(ZERO);

        response.setDiscountedSubtotal(ZERO);

        response.setShippingCharge(ZERO);

        response.setShippingSavings(ZERO);

        response.setTaxableAmount(ZERO);

        response.setTaxAmount(ZERO);

        response.setTotalDiscountAmount(ZERO);

        response.setTotalSavings(ZERO);

        response.setTotalAmount(ZERO);

        response.setFreeShippingEligible(false);

        response.setProductDiscountApplied(false);

        response.setCouponDiscountApplied(false);

        response.setPricingComplete(false);

        if (response.isFreeShippingEnabled()) {

            response.setRemainingForFreeShipping(
                    response.getFreeShippingThreshold());

        } else {

            response.setRemainingForFreeShipping(ZERO);
        }

        return response;
    }


    // ==========================================
    // 14. CALCULATE COMPLETE CHECKOUT PRICING
    // ==========================================

    public CheckoutPricingResponse calculatePricing(
            List<CheckoutItemResponse> items,
            CheckoutCouponResponse coupon,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        if (items == null || items.isEmpty()) {

            return createEmptyPricing(settings);
        }

        // 1. Calculate original merchandise subtotal.

        BigDecimal originalSubtotal =
                calculateOriginalSubtotal(items);

        // 2. Calculate merchandise subtotal after
        // product discounts.

        BigDecimal subtotal =
                calculateSubtotal(items);

        // 3. Resolve validated coupon discount.

        BigDecimal couponDiscountAmount =
                resolveCouponDiscount(
                        coupon,
                        subtotal,
                        settings);

        // 4. Resolve coupon code.

        String couponCode = null;

        if (couponDiscountAmount.signum() > 0) {

            couponCode =
                    normalizeCouponCode(
                            coupon.getCouponCode());
        }

        // 5. Calculate complete pricing breakdown.

        return calculatePricing(
                originalSubtotal,
                subtotal,
                couponCode,
                couponDiscountAmount,
                settings);
    }


    // ==========================================
    // 15. CALCULATE PRICING FROM ORDER TOTALS
    // ==========================================

    public CheckoutPricingResponse calculatePricing(
            BigDecimal originalSubtotal,
            BigDecimal subtotal,
            String couponCode,
            BigDecimal couponDiscountAmount,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        originalSubtotal =
                validateMoney(
                        originalSubtotal,
                        "Original subtotal");

        subtotal =
                validateMoney(
                        subtotal,
                        "Merchandise subtotal");

        couponDiscountAmount =
                validateMoney(
                        couponDiscountAmount,
                        "Coupon discount");

        if (originalSubtotal.signum() <= 0
                || subtotal.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Merchandise subtotal must be greater than zero");
        }

        String normalizedCouponCode =
                normalizeOptionalCouponCode(couponCode);

        // Validate coupon association.

        if (normalizedCouponCode == null

                && couponDiscountAmount.signum() > 0) {

            throw new IllegalArgumentException(
                    "Coupon code is required for coupon discount");
        }

        if (normalizedCouponCode != null) {

            if (!settings.isCouponEnabled()) {

                throw new IllegalArgumentException(
                        "Coupons are currently disabled");
            }

            if (couponDiscountAmount.signum() <= 0) {

                throw new IllegalArgumentException(
                        "Coupon discount must be greater than zero");
            }
        }

        // 1. Calculate product discounts.

        BigDecimal productDiscountAmount =
                calculateProductDiscount(
                        originalSubtotal,
                        subtotal);

        // 2. Calculate discounted merchandise subtotal.

        BigDecimal discountedSubtotal =
                calculateDiscountedSubtotal(
                        subtotal,
                        couponDiscountAmount);

        // 3. Calculate shipping charge.

        BigDecimal shippingCharge =
                calculateShippingCharge(
                        subtotal,
                        couponDiscountAmount,
                        settings);

        // 4. Calculate tax amount.

        BigDecimal taxAmount =
                calculateTaxAmount(
                        subtotal,
                        couponDiscountAmount,
                        shippingCharge,
                        settings);

        // 5. Calculate final payable amount.

        BigDecimal totalAmount =
                calculateTotalAmount(
                        discountedSubtotal,
                        shippingCharge,
                        taxAmount);

        // 6. Calculate total merchandise discounts.

        BigDecimal totalDiscountAmount =
                calculateTotalDiscount(
                        productDiscountAmount,
                        couponDiscountAmount);

        // 7. Create response.

        CheckoutPricingResponse response =
                createBaseResponse(settings);

        response.setOriginalSubtotal(
                originalSubtotal);

        response.setProductDiscountAmount(
                productDiscountAmount);

        response.setSubtotal(subtotal);

        response.setCouponCode(
                normalizedCouponCode);

        response.setCouponDiscountAmount(
                couponDiscountAmount);

        response.setDiscountedSubtotal(
                discountedSubtotal);

        response.setShippingCharge(
                shippingCharge);

        response.setTaxAmount(taxAmount);

        response.setTotalDiscountAmount(
                totalDiscountAmount);

        response.setTotalAmount(totalAmount);

        response.setProductDiscountApplied(
                productDiscountAmount.signum() > 0);

        response.setCouponDiscountApplied(
                couponDiscountAmount.signum() > 0);

        // 8. Populate shipping breakdown.

        populateShippingDetails(
                response,
                settings);

        // 9. Populate tax breakdown.

        populateTaxDetails(
                response,
                settings);

        // 10. Calculate total savings.

        response.setTotalSavings(
                calculateTotalSavings(
                        productDiscountAmount,
                        couponDiscountAmount,
                        response.getShippingSavings()));

        // 11. Evaluate configured order amount limits.

        populateOrderAmountLimits(
                response,
                settings);

        // 12. Validate complete pricing consistency.

        validatePricingConsistency(response);

        response.setPricingComplete(true);

        return response;
    }


    // ==========================================
    // 16. POPULATE SHIPPING DETAILS
    // ==========================================

    private void populateShippingDetails(
            CheckoutPricingResponse response,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        Objects.requireNonNull(
                response,
                "Checkout pricing response is required");

        if (!settings.isShippingEnabled()) {

            response.setShippingEnabled(false);

            response.setStandardShippingCharge(ZERO);

            response.setShippingCharge(ZERO);

            response.setFreeShippingEnabled(false);

            response.setFreeShippingEligible(false);

            response.setRemainingForFreeShipping(ZERO);

            response.setShippingSavings(ZERO);

            return;
        }

        response.setShippingEnabled(true);

        BigDecimal standardShippingCharge =
                validateMoney(
                        settings.getDefaultShippingCharge(),
                        "Standard shipping charge");

        response.setStandardShippingCharge(
                standardShippingCharge);

        response.setFreeShippingEnabled(
                settings.isFreeShippingEnabled());

        response.setFreeShippingThreshold(
                settings.getFreeShippingThreshold());

        boolean freeShippingEligible =

                settings.isFreeShippingEnabled()

                && shippingCalculationService
                        .isEligibleForFreeShipping(
                                response.getSubtotal(),
                                response.getCouponDiscountAmount(),
                                settings);

        response.setFreeShippingEligible(
                freeShippingEligible);

        BigDecimal remainingForFreeShipping = ZERO;

        if (settings.isFreeShippingEnabled()

                && !freeShippingEligible) {

            remainingForFreeShipping =
                    settings.getFreeShippingThreshold()

                            .subtract(
                                    response.getDiscountedSubtotal())

                            .max(ZERO);
        }

        response.setRemainingForFreeShipping(
                normalizeMoney(remainingForFreeShipping));

        BigDecimal shippingSavings =
                standardShippingCharge

                        .subtract(response.getShippingCharge())

                        .max(ZERO);

        response.setShippingSavings(
                normalizeMoney(shippingSavings));
    }


    // ==========================================
    // 17. POPULATE TAX DETAILS
    // ==========================================

    private void populateTaxDetails(
            CheckoutPricingResponse response,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        Objects.requireNonNull(
                response,
                "Checkout pricing response is required");

        if (!settings.isTaxEnabled()) {

            response.setTaxEnabled(false);

            response.setTaxOnShipping(false);

            response.setTaxPercentage(ZERO);

            response.setTaxableAmount(ZERO);

            response.setTaxAmount(ZERO);

            return;
        }

        response.setTaxEnabled(true);

        response.setTaxOnShipping(
                settings.isTaxOnShipping());

        response.setTaxPercentage(
                settings.getDefaultTaxPercentage());

        BigDecimal taxableAmount =
                taxCalculationService
                        .calculateTaxableAmount(
                                response.getSubtotal(),
                                response.getCouponDiscountAmount(),
                                response.getShippingCharge(),
                                settings);

        response.setTaxableAmount(
                validateMoney(
                        taxableAmount,
                        "Taxable amount"));
    }


    // ==========================================
    // 18. POPULATE ORDER AMOUNT LIMITS
    // ==========================================

    private void populateOrderAmountLimits(
            CheckoutPricingResponse response,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        Objects.requireNonNull(
                response,
                "Checkout pricing response is required");

        BigDecimal minimumOrderAmount =
                paymentConfigurationService
                        .getMinimumOrderAmount(settings);

        BigDecimal maximumOrderAmount =
                paymentConfigurationService
                        .getMaximumOrderAmount(settings);

        BigDecimal totalAmount =
                validateMoney(
                        response.getTotalAmount(),
                        "Total amount");

        response.setMinimumOrderAmount(
                minimumOrderAmount);

        response.setMaximumOrderAmount(
                maximumOrderAmount);

        response.setMinimumOrderAmountMet(
                totalAmount.compareTo(
                        minimumOrderAmount) >= 0);

        response.setMaximumOrderAmountExceeded(
                totalAmount.compareTo(
                        maximumOrderAmount) > 0);
    }


    // ==========================================
    // 19. VALIDATE FINAL CHECKOUT AMOUNT
    // ==========================================

    public void validateFinalCheckoutAmount(
            CheckoutPricingResponse pricing,
            ApplicationSettingSnapshot settings) {

        validateSettings(settings);

        Objects.requireNonNull(
                pricing,
                "Checkout pricing response is required");

        if (!pricing.isPricingComplete()) {

            throw new IllegalArgumentException(
                    "Checkout pricing is incomplete");
        }

        validatePricingConsistency(pricing);

        if (!settings.getCurrency().equalsIgnoreCase(
                pricing.getCurrency())) {

            throw new IllegalArgumentException(
                    "Checkout currency is invalid");
        }

        paymentConfigurationService
                .validateOrderAmount(
                        pricing.getTotalAmount(),
                        settings);
    }


    // ==========================================
    // 20. VALIDATE INDIVIDUAL ITEM PRICING
    // ==========================================

    public void validateItemPricing(
            CheckoutItemResponse item) {

        Objects.requireNonNull(
                item,
                "Checkout item is required");

        if (item.getQuantity() <= 0) {

            throw new IllegalArgumentException(
                    "Checkout item quantity must be greater than zero");
        }

        BigDecimal originalUnitPrice =
                validateMoney(
                        item.getOriginalUnitPrice(),
                        "Original unit price");

        BigDecimal unitPrice =
                validateMoney(
                        item.getUnitPrice(),
                        "Effective unit price");

        if (originalUnitPrice.signum() <= 0

                || unitPrice.signum() <= 0) {

            throw new IllegalArgumentException(
                    "Product price must be greater than zero");
        }

        if (unitPrice.compareTo(originalUnitPrice) > 0) {

            throw new IllegalArgumentException(
                    "Effective price cannot exceed original price");
        }

        BigDecimal quantity =
                BigDecimal.valueOf(item.getQuantity());

        BigDecimal expectedOriginalSubtotal =
                normalizeMoney(
                        originalUnitPrice.multiply(quantity));

        BigDecimal expectedSubtotal =
                normalizeMoney(
                        unitPrice.multiply(quantity));

        BigDecimal expectedSavings =
                normalizeMoney(
                        expectedOriginalSubtotal.subtract(
                                expectedSubtotal));

        BigDecimal expectedUnitDiscount =
                normalizeMoney(
                        originalUnitPrice.subtract(unitPrice));

        validateAmountEquals(
                item.getOriginalSubtotal(),
                expectedOriginalSubtotal,
                "Original item subtotal");

        validateAmountEquals(
                item.getSubtotal(),
                expectedSubtotal,
                "Item subtotal");

        validateAmountEquals(
                item.getTotalSavings(),
                expectedSavings,
                "Item savings");

        validateAmountEquals(
                item.getDiscountAmount(),
                expectedUnitDiscount,
                "Unit discount");
    }


    // ==========================================
    // 21. VALIDATE PRICING CONSISTENCY
    // ==========================================

    public void validatePricingConsistency(
            CheckoutPricingResponse pricing) {

        Objects.requireNonNull(
                pricing,
                "Checkout pricing response is required");

        BigDecimal originalSubtotal =
                validateMoney(
                        pricing.getOriginalSubtotal(),
                        "Original subtotal");

        BigDecimal subtotal =
                validateMoney(
                        pricing.getSubtotal(),
                        "Merchandise subtotal");

        BigDecimal productDiscountAmount =
                validateMoney(
                        pricing.getProductDiscountAmount(),
                        "Product discount");

        BigDecimal couponDiscountAmount =
                validateMoney(
                        pricing.getCouponDiscountAmount(),
                        "Coupon discount");

        BigDecimal discountedSubtotal =
                validateMoney(
                        pricing.getDiscountedSubtotal(),
                        "Discounted subtotal");

        BigDecimal shippingCharge =
                validateMoney(
                        pricing.getShippingCharge(),
                        "Shipping charge");

        BigDecimal shippingSavings =
                validateMoney(
                        pricing.getShippingSavings(),
                        "Shipping savings");

        BigDecimal taxAmount =
                validateMoney(
                        pricing.getTaxAmount(),
                        "Tax amount");

        BigDecimal expectedProductDiscount =
                calculateProductDiscount(
                        originalSubtotal,
                        subtotal);

        BigDecimal expectedDiscountedSubtotal =
                calculateDiscountedSubtotal(
                        subtotal,
                        couponDiscountAmount);

        BigDecimal expectedTotalDiscount =
                calculateTotalDiscount(
                        productDiscountAmount,
                        couponDiscountAmount);

        BigDecimal expectedTotalSavings =
                calculateTotalSavings(
                        productDiscountAmount,
                        couponDiscountAmount,
                        shippingSavings);

        BigDecimal expectedTotalAmount =
                calculateTotalAmount(
                        discountedSubtotal,
                        shippingCharge,
                        taxAmount);

        validateAmountEquals(
                productDiscountAmount,
                expectedProductDiscount,
                "Product discount");

        validateAmountEquals(
                discountedSubtotal,
                expectedDiscountedSubtotal,
                "Discounted subtotal");

        validateAmountEquals(
                pricing.getTotalDiscountAmount(),
                expectedTotalDiscount,
                "Total discount");

        validateAmountEquals(
                pricing.getTotalSavings(),
                expectedTotalSavings,
                "Total savings");

        validateAmountEquals(
                pricing.getTotalAmount(),
                expectedTotalAmount,
                "Final payable amount");

        BigDecimal standardShippingCharge =
                validateMoney(
                        pricing.getStandardShippingCharge(),
                        "Standard shipping charge");

        if (shippingCharge.compareTo(
                standardShippingCharge) > 0) {

            throw new IllegalArgumentException(
                    "Shipping charge exceeds standard shipping charge");
        }

        validateAmountEquals(
                shippingSavings,
                standardShippingCharge.subtract(shippingCharge),
                "Shipping savings");

        if (!pricing.isShippingEnabled()

                && shippingCharge.signum() != 0) {

            throw new IllegalArgumentException(
                    "Shipping charge must be zero when shipping is disabled");
        }

        if (!pricing.isTaxEnabled()

                && taxAmount.signum() != 0) {

            throw new IllegalArgumentException(
                    "Tax amount must be zero when tax is disabled");
        }

        if (pricing.isFreeShippingEligible()

                && shippingCharge.signum() != 0) {

            throw new IllegalArgumentException(
                    "Free shipping orders cannot have a shipping charge");
        }

        if (couponDiscountAmount.signum() > 0

                && normalizeOptionalCouponCode(
                        pricing.getCouponCode()) == null) {

            throw new IllegalArgumentException(
                    "Coupon code is required for coupon discount");
        }

        if (pricing.isProductDiscountApplied()

                != (productDiscountAmount.signum() > 0)) {

            throw new IllegalArgumentException(
                    "Product discount status is inconsistent");
        }

        if (pricing.isCouponDiscountApplied()

                != (couponDiscountAmount.signum() > 0)) {

            throw new IllegalArgumentException(
                    "Coupon discount status is inconsistent");
        }
    }


    // ==========================================
    // 22. VALIDATE MONETARY EQUALITY
    // ==========================================

    private void validateAmountEquals(
            BigDecimal actual,
            BigDecimal expected,
            String fieldName) {

        actual =
                validateMoney(actual, fieldName);

        expected =
                validateMoney(expected, fieldName);

        if (actual.compareTo(expected) != 0) {

            throw new IllegalArgumentException(
                    fieldName + " is inconsistent");
        }
    }


    // ==========================================
    // 23. VALIDATE MONETARY VALUE
    // ==========================================

    private BigDecimal validateMoney(
            BigDecimal amount,
            String fieldName) {

        if (amount == null) {

            throw new IllegalArgumentException(
                    fieldName + " is required");
        }

        if (amount.signum() < 0) {

            throw new IllegalArgumentException(
                    fieldName + " cannot be negative");
        }

        try {

            return amount.setScale(
                    MONEY_SCALE,
                    RoundingMode.UNNECESSARY);

        } catch (ArithmeticException ex) {

            throw new IllegalArgumentException(
                    fieldName
                            + " cannot contain more than two decimal places",
                    ex);
        }
    }


    // ==========================================
    // 24. NORMALIZE MONETARY VALUE
    // ==========================================

    private BigDecimal normalizeMoney(
            BigDecimal amount) {

        Objects.requireNonNull(
                amount,
                "Monetary amount is required");

        return amount.setScale(
                MONEY_SCALE,
                RoundingMode.HALF_UP);
    }


    // ==========================================
    // 25. NORMALIZE COUPON CODE
    // ==========================================

    private String normalizeCouponCode(
            String couponCode) {

        if (couponCode == null
                || couponCode.isBlank()) {

            throw new IllegalArgumentException(
                    "Coupon code is required");
        }

        String normalizedCode =
                couponCode.trim()
                        .toUpperCase(Locale.ROOT);

        if (!normalizedCode.matches(
                "^[A-Z0-9_-]{3,50}$")) {

            throw new IllegalArgumentException(
                    "Coupon code format is invalid");
        }

        return normalizedCode;
    }


    // ==========================================
    // 26. NORMALIZE OPTIONAL COUPON CODE
    // ==========================================

    private String normalizeOptionalCouponCode(
            String couponCode) {

        if (couponCode == null
                || couponCode.isBlank()) {

            return null;
        }

        return normalizeCouponCode(couponCode);
    }


    // ==========================================
    // 27. VALIDATE CHECKOUT ITEMS
    // ==========================================

    private void validateItems(
            List<CheckoutItemResponse> items) {

        if (items == null || items.isEmpty()) {

            throw new IllegalArgumentException(
                    "Checkout items are required");
        }
    }


    // ==========================================
    // 28. VALIDATE CONFIGURATION SNAPSHOT
    // ==========================================

    private void validateSettings(
            ApplicationSettingSnapshot settings) {

        Objects.requireNonNull(
                settings,
                "Application configuration snapshot is required");
    }
}