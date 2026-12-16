package com.ecommerce.dto.report;

import java.math.BigDecimal;
import java.time.LocalDate;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CouponReportResponse {

    private LocalDate startDate;

    private LocalDate endDate;


    // Coupon statistics

    private long totalCoupons;

    private long activeCoupons;

    private long inactiveCoupons;

    private long availableCoupons;

    private long expiredCoupons;

    private long upcomingCoupons;

    private long deletedCoupons;


    // Coupon usage statistics

    private long totalCouponUsages;

    private long reservedUsages;

    private long redeemedUsages;

    private long releasedUsages;

    private long uniqueCustomers;

    private long ordersWithCoupons;


    // Discount statistics

    private BigDecimal totalRedeemedDiscount;

    private BigDecimal totalReservedDiscount;

    private BigDecimal averageRedeemedDiscount;

    private BigDecimal couponRedemptionRate;

    private String currency;

}