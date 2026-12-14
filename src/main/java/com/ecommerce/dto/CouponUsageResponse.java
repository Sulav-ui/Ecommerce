package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.CouponUsageStatus;
import com.ecommerce.enums.DiscountType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CouponUsageResponse {

    private Long id;


    // ==========================================
    // COUPON INFORMATION
    // ==========================================

    private Long couponId;

    private String couponCode;

    private DiscountType discountType;

    private BigDecimal discountValue;


    // ==========================================
    // CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;


    // ==========================================
    // ORDER INFORMATION
    // ==========================================

    private Long orderId;

    private String orderNumber;


    // ==========================================
    // DISCOUNT INFORMATION
    // ==========================================

    private BigDecimal orderSubtotal;

    private BigDecimal discountAmount;

    private BigDecimal discountedSubtotal;

    private String currency;


    // ==========================================
    // USAGE STATUS
    // ==========================================

    private CouponUsageStatus usageStatus;

    private boolean countedTowardsLimit;


    // ==========================================
    // RESERVATION AND REDEMPTION
    // ==========================================

    private LocalDateTime reservedAt;

    private LocalDateTime redeemedAt;

    private LocalDateTime releasedAt;

    private String releaseReason;


    // ==========================================
    // AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}