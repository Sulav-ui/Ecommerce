package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.DiscountType;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutCouponResponse {

    private boolean couponEnabled;

    private boolean couponRequested;

    private boolean valid;

    private boolean applied;

    private String couponCode;

    private String description;

    private DiscountType discountType;

    private BigDecimal discountValue;

    private BigDecimal minimumOrderAmount;

    private BigDecimal maximumDiscountAmount;

    private BigDecimal eligibleSubtotal =
            BigDecimal.ZERO;

    private BigDecimal discountAmount =
            BigDecimal.ZERO;

    private BigDecimal remainingForMinimumOrder =
            BigDecimal.ZERO;

    private LocalDateTime expiresAt;

    private String message;
}