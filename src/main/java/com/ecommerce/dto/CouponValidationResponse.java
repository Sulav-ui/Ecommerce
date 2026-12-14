package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.DiscountType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CouponValidationResponse {

    private boolean valid;

    private String message;

    private String couponCode;

    private String description;

    private DiscountType discountType;

    private BigDecimal discountValue;


    // ==========================================
    // ORDER REQUIREMENTS
    // ==========================================

    private BigDecimal minimumOrderAmount;

    private BigDecimal maximumDiscountAmount;

    private BigDecimal additionalAmountRequired;


    // ==========================================
    // DISCOUNT CALCULATION
    // ==========================================

    private BigDecimal subtotal;

    private BigDecimal discountAmount;

    private BigDecimal discountedSubtotal;

    private String currency;


    // ==========================================
    // COUPON VALIDITY
    // ==========================================

    private LocalDateTime endDate;

}