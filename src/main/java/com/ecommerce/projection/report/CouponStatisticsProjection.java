package com.ecommerce.projection.report;

public interface CouponStatisticsProjection {

    Long getTotalCoupons();

    Long getActiveCoupons();

    Long getInactiveCoupons();

    Long getAvailableCoupons();

    Long getExpiredCoupons();

    Long getUpcomingCoupons();

    Long getDeletedCoupons();

}