package com.ecommerce.repository.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Coupon;
import com.ecommerce.enums.CouponUsageStatus;

import com.ecommerce.projection.report.CouponStatisticsProjection;
import com.ecommerce.projection.report.CouponUsageProjection;

public interface CouponReportRepository
        extends Repository<Coupon, Long> {


    // ==========================================
    // 1. GET COUPON STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(c.id) AS totalCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.active = TRUE
                    AND c.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS activeCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.active = FALSE
                    AND c.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS inactiveCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.active = TRUE
                    AND c.is_deleted = FALSE
                    AND c.start_date <= :currentTime
                    AND c.end_date > :currentTime
                    THEN 1 ELSE 0
                END
            ), 0) AS availableCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.is_deleted = FALSE
                    AND c.end_date <= :currentTime
                    THEN 1 ELSE 0
                END
            ), 0) AS expiredCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.is_deleted = FALSE
                    AND c.start_date > :currentTime
                    THEN 1 ELSE 0
                END
            ), 0) AS upcomingCoupons,

            COALESCE(SUM(
                CASE
                    WHEN c.is_deleted = TRUE
                    THEN 1 ELSE 0
                END
            ), 0) AS deletedCoupons

        FROM coupons c

        """, nativeQuery = true)
    CouponStatisticsProjection getCouponStatistics(

            @Param("currentTime")
            LocalDateTime currentTime
    );


    // ==========================================
    // 2. COUNT ALL COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c
        """)
    long countAllCoupons();


    // ==========================================
    // 3. COUNT ACTIVE COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.active = true

            AND c.deleted = false
        """)
    long countActiveCoupons();


    // ==========================================
    // 4. COUNT INACTIVE COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.active = false

            AND c.deleted = false
        """)
    long countInactiveCoupons();


    // ==========================================
    // 5. COUNT AVAILABLE COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.active = true

            AND c.deleted = false

            AND c.startDate <= :currentTime

            AND c.endDate > :currentTime
        """)
    long countAvailableCoupons(

            @Param("currentTime")
            LocalDateTime currentTime
    );


    // ==========================================
    // 6. COUNT EXPIRED COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.deleted = false

            AND c.endDate <= :currentTime
        """)
    long countExpiredCoupons(

            @Param("currentTime")
            LocalDateTime currentTime
    );


    // ==========================================
    // 7. COUNT UPCOMING COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.deleted = false

            AND c.startDate > :currentTime
        """)
    long countUpcomingCoupons(

            @Param("currentTime")
            LocalDateTime currentTime
    );


    // ==========================================
    // 8. COUNT DELETED COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Coupon c

        WHERE c.deleted = true
        """)
    long countDeletedCoupons();


    // ==========================================
    // 9. GET COUPON USAGE REPORT
    // ==========================================

    @Query("""
        SELECT
            u.usageStatus AS usageStatus,

            COUNT(u.id) AS usageCount,

            COUNT(DISTINCT u.customer.id)
                AS uniqueCustomers,

            COUNT(DISTINCT u.order.id)
                AS orderCount,

            COALESCE(
                SUM(u.discountAmount), 0
            ) AS totalDiscountAmount

        FROM CouponUsage u

        WHERE u.createdAt >= :startDate

            AND u.createdAt < :endDate

        GROUP BY u.usageStatus
        """)
    List<CouponUsageProjection> getCouponUsageReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 10. GET ALL-TIME COUPON USAGE REPORT
    // ==========================================

    @Query("""
        SELECT
            u.usageStatus AS usageStatus,

            COUNT(u.id) AS usageCount,

            COUNT(DISTINCT u.customer.id)
                AS uniqueCustomers,

            COUNT(DISTINCT u.order.id)
                AS orderCount,

            COALESCE(
                SUM(u.discountAmount), 0
            ) AS totalDiscountAmount

        FROM CouponUsage u

        GROUP BY u.usageStatus
        """)
    List<CouponUsageProjection>
            getAllTimeCouponUsageReport();


    // ==========================================
    // 11. COUNT TOTAL COUPON USAGES
    // ==========================================

    @Query("""
        SELECT COUNT(u.id)

        FROM CouponUsage u

        WHERE u.createdAt >= :startDate

            AND u.createdAt < :endDate
        """)
    long countCouponUsages(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 12. COUNT COUPON USAGES BY STATUS
    // ==========================================

    @Query("""
        SELECT COUNT(u.id)

        FROM CouponUsage u

        WHERE u.usageStatus = :usageStatus

            AND u.createdAt >= :startDate

            AND u.createdAt < :endDate
        """)
    long countCouponUsagesByStatus(

            @Param("usageStatus")
            CouponUsageStatus usageStatus,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 13. COUNT UNIQUE COUPON CUSTOMERS
    // ==========================================

    @Query("""
        SELECT COUNT(DISTINCT u.customer.id)

        FROM CouponUsage u

        WHERE u.createdAt >= :startDate

            AND u.createdAt < :endDate
        """)
    long countUniqueCouponCustomers(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 14. COUNT ORDERS WITH COUPONS
    // ==========================================

    @Query("""
        SELECT COUNT(DISTINCT u.order.id)

        FROM CouponUsage u

        WHERE u.createdAt >= :startDate

            AND u.createdAt < :endDate
        """)
    long countOrdersWithCoupons(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 15. GET TOTAL REDEEMED DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(u.discountAmount), 0
        )

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.REDEEMED

            AND u.redeemedAt >= :startDate

            AND u.redeemedAt < :endDate
        """)
    BigDecimal getTotalRedeemedDiscount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 16. GET TOTAL RESERVED DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(u.discountAmount), 0
        )

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.RESERVED

            AND u.createdAt >= :startDate

            AND u.createdAt < :endDate
        """)
    BigDecimal getTotalReservedDiscount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 17. GET ALL-TIME REDEEMED DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(u.discountAmount), 0
        )

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.REDEEMED
        """)
    BigDecimal getAllTimeRedeemedDiscount();


    // ==========================================
    // 18. GET ALL-TIME RESERVED DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(u.discountAmount), 0
        )

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.RESERVED
        """)
    BigDecimal getAllTimeReservedDiscount();


    // ==========================================
    // 19. COUNT REDEMPTION EVENTS
    // ==========================================

    @Query("""
        SELECT COUNT(u.id)

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.REDEEMED

            AND u.redeemedAt >= :startDate

            AND u.redeemedAt < :endDate
        """)
    long countRedeemedCoupons(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 20. COUNT COUPON RELEASE EVENTS
    // ==========================================

    @Query("""
        SELECT COUNT(u.id)

        FROM CouponUsage u

        WHERE u.usageStatus =
            com.ecommerce.enums.CouponUsageStatus.RELEASED

            AND u.releasedAt >= :startDate

            AND u.releasedAt < :endDate
        """)
    long countReleasedCoupons(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );

}