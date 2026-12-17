package com.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

import com.ecommerce.enums.PaymentMethod;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PublicConfigurationResponse {

    // ==========================================
    // 1. GENERAL CONFIGURATION
    // ==========================================

    private String storeName;

    private String currency;

    private boolean maintenanceMode;


    // ==========================================
    // 2. SHIPPING CONFIGURATION
    // ==========================================

    private boolean shippingEnabled;

    private BigDecimal defaultShippingCharge;

    private boolean freeShippingEnabled;

    private BigDecimal freeShippingThreshold;


    // ==========================================
    // 3. TAX CONFIGURATION
    // ==========================================

    private boolean taxEnabled;

    private BigDecimal defaultTaxPercentage;


    // ==========================================
    // 4. PAYMENT CONFIGURATION
    // ==========================================

    private List<PaymentMethod> supportedPaymentMethods;

    private BigDecimal minimumOrderAmount;

    private BigDecimal maximumOrderAmount;


    // ==========================================
    // 5. PRODUCT CONFIGURATION
    // ==========================================

    private boolean productDiscountEnabled;


    // ==========================================
    // 6. CART CONFIGURATION
    // ==========================================

    private int maxCartItems;

    private int maxQuantityPerItem;

    private boolean couponEnabled;

    private boolean checkoutEnabled;
}