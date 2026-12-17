package com.ecommerce.dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPricingResponse {

    // Merchandise pricing

    private BigDecimal originalSubtotal =
            BigDecimal.ZERO;

    private BigDecimal productDiscountAmount =
            BigDecimal.ZERO;

    private BigDecimal subtotal =
            BigDecimal.ZERO;

    // Coupon pricing

    private String couponCode;

    private BigDecimal couponDiscountAmount =
            BigDecimal.ZERO;

    private BigDecimal discountedSubtotal =
            BigDecimal.ZERO;

    // Shipping information

    private boolean shippingEnabled;

    private BigDecimal standardShippingCharge =
            BigDecimal.ZERO;

    private BigDecimal shippingCharge =
            BigDecimal.ZERO;

    private boolean freeShippingEnabled;

    private boolean freeShippingEligible;

    private BigDecimal freeShippingThreshold =
            BigDecimal.ZERO;

    private BigDecimal remainingForFreeShipping =
            BigDecimal.ZERO;

    private BigDecimal shippingSavings =
            BigDecimal.ZERO;

    // Tax information

    private boolean taxEnabled;

    private boolean taxOnShipping;

    private BigDecimal taxPercentage =
            BigDecimal.ZERO;

    private BigDecimal taxableAmount =
            BigDecimal.ZERO;

    private BigDecimal taxAmount =
            BigDecimal.ZERO;

    // Final pricing

    private BigDecimal totalDiscountAmount =
            BigDecimal.ZERO;

    private BigDecimal totalSavings =
            BigDecimal.ZERO;

    private BigDecimal totalAmount =
            BigDecimal.ZERO;

    private String currency;

    // Order amount limits

    private BigDecimal minimumOrderAmount =
            BigDecimal.ZERO;

    private BigDecimal maximumOrderAmount =
            BigDecimal.ZERO;

    // Pricing status

    private boolean productDiscountApplied;

    private boolean couponDiscountApplied;

    private boolean minimumOrderAmountMet;

    private boolean maximumOrderAmountExceeded;

    private boolean pricingComplete;
}