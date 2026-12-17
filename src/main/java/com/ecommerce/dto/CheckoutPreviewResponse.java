package com.ecommerce.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.ecommerce.enums.PaymentMethod;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPreviewResponse {

    // Customer information

    private Long customerId;

    private String customerFirstName;

    private String customerLastName;

    private String customerEmail;

    // Store information

    private String storeName;

    private String currency;

    // Cart information

    private Long cartId;

    private int totalItems;

    private long totalQuantity;

    private List<CheckoutItemResponse> items =
            new ArrayList<>();

    // Shipping address information

    private Long selectedAddressId;

    private CheckoutAddressResponse shippingAddress;

    private List<CheckoutAddressResponse> availableAddresses =
            new ArrayList<>();

    // Coupon information

    private CheckoutCouponResponse coupon;

    // Payment information

    private PaymentMethod selectedPaymentMethod;

    private List<CheckoutPaymentMethodResponse> paymentMethods =
            new ArrayList<>();

    // Pricing information

    private CheckoutPricingResponse pricing;

    // Validation information

    private CheckoutValidationResponse validation;

    // Application configuration

    private boolean maintenanceMode;

    private boolean checkoutEnabled;

    private boolean paymentGatewayAvailable;

    // Preview information

    private Instant previewedAt;

    private Instant configurationCapturedAt;

    private String message;


    // ==========================================
    // 1. CHECK CHECKOUT ELIGIBILITY
    // ==========================================

    public boolean isCheckoutEligible() {

        return validation != null

                && validation.isCheckoutEligible()

                && pricing != null

                && pricing.isPricingComplete()

                && pricing.isMinimumOrderAmountMet()

                && !pricing.isMaximumOrderAmountExceeded()

                && checkoutEnabled

                && !maintenanceMode

                && paymentGatewayAvailable

                && shippingAddress != null

                && shippingAddress.isValid()

                && selectedPaymentMethod != null

                && paymentMethods != null

                && paymentMethods.stream().anyMatch(method ->

                        method != null

                        && method.getPaymentMethod()
                                == selectedPaymentMethod

                        && method.isAvailable())

                && items != null

                && !items.isEmpty()

                && items.stream().allMatch(item ->

                        item != null

                        && item.isCheckoutEligible());
    }


    // ==========================================
    // 2. CHECK WHETHER CART IS EMPTY
    // ==========================================

    public boolean isCartEmpty() {

        return items == null || items.isEmpty();
    }


    // ==========================================
    // 3. CHECK WHETHER ADDRESS IS SELECTED
    // ==========================================

    public boolean isAddressSelected() {

        return selectedAddressId != null

                && shippingAddress != null

                && selectedAddressId.equals(
                        shippingAddress.getAddressId());
    }


    // ==========================================
    // 4. CHECK WHETHER PAYMENT METHOD IS SELECTED
    // ==========================================

    public boolean isPaymentMethodSelected() {

        return selectedPaymentMethod != null;
    }


    // ==========================================
    // 5. CHECK WHETHER COUPON IS APPLIED
    // ==========================================

    public boolean isCouponApplied() {

        return coupon != null

                && coupon.isValid()

                && coupon.isApplied();
    }


    // ==========================================
    // 6. CHECK WHETHER PRICING IS AVAILABLE
    // ==========================================

    public boolean isPricingAvailable() {

        return pricing != null

                && pricing.isPricingComplete();
    }
}