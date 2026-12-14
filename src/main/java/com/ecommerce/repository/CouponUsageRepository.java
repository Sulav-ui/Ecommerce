package com.ecommerce.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.CouponUsage;
import com.ecommerce.enums.CouponUsageStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface CouponUsageRepository
        extends JpaRepository<CouponUsage, Long> {

    // ==========================================
    // 1. FIND COUPON USAGE BY ORDER
    // ==========================================

    Optional<CouponUsage> findByOrderId(
            Long orderId
    );

    boolean existsByOrderId(
            Long orderId
    );


    // ==========================================
    // 2. FIND CUSTOMER-OWNED COUPON USAGE
    // ==========================================

    Optional<CouponUsage> findByOrderIdAndCustomerId(
            Long orderId,
            Long customerId
    );

    Optional<CouponUsage> findByIdAndCustomerId(
            Long usageId,
            Long customerId
    );


    // ==========================================
    // 3. GET COUPON USAGE HISTORY
    // ==========================================

    Page<CouponUsage> findByCouponId(
            Long couponId,
            Pageable pageable
    );

    Page<CouponUsage> findByCustomerId(
            Long customerId,
            Pageable pageable
    );

    Page<CouponUsage> findByUsageStatus(
            CouponUsageStatus usageStatus,
            Pageable pageable
    );


    // ==========================================
    // 4. FILTER COUPON USAGE HISTORY
    // ==========================================

    Page<CouponUsage> findByCouponIdAndUsageStatus(
            Long couponId,
            CouponUsageStatus usageStatus,
            Pageable pageable
    );

    Page<CouponUsage> findByCustomerIdAndUsageStatus(
            Long customerId,
            CouponUsageStatus usageStatus,
            Pageable pageable
    );

    Page<CouponUsage> findByCouponIdAndCustomerId(
            Long couponId,
            Long customerId,
            Pageable pageable
    );


    // ==========================================
    // 5. COUNT TOTAL COUPON USAGES
    // ==========================================

    long countByCouponId(
            Long couponId
    );

    long countByCouponIdAndUsageStatus(
            Long couponId,
            CouponUsageStatus usageStatus
    );

    long countByCouponIdAndUsageStatusIn(
            Long couponId,
            Collection<CouponUsageStatus> statuses
    );


    // ==========================================
    // 6. COUNT CUSTOMER COUPON USAGES
    // ==========================================

    long countByCouponIdAndCustomerId(
            Long couponId,
            Long customerId
    );

    long countByCouponIdAndCustomerIdAndUsageStatus(
            Long couponId,
            Long customerId,
            CouponUsageStatus usageStatus
    );

    long countByCouponIdAndCustomerIdAndUsageStatusIn(
            Long couponId,
            Long customerId,
            Collection<CouponUsageStatus> statuses
    );


    // ==========================================
    // 7. CHECK CUSTOMER COUPON USAGE
    // ==========================================

    boolean existsByCouponIdAndCustomerIdAndUsageStatusIn(
            Long couponId,
            Long customerId,
            Collection<CouponUsageStatus> statuses
    );


    // ==========================================
    // 8. COUNT ALL USAGES BY STATUS
    // ==========================================

    long countByUsageStatus(
            CouponUsageStatus usageStatus
    );


    // ==========================================
    // 9. CALCULATE TOTAL DISCOUNT BY COUPON
    // ==========================================

    @Query("""
        SELECT COALESCE(SUM(cu.discountAmount), 0)
        FROM CouponUsage cu
        WHERE cu.coupon.id = :couponId
        AND cu.usageStatus = :usageStatus
    """)
    BigDecimal sumDiscountAmountByCouponIdAndStatus(

            @Param("couponId")
            Long couponId,

            @Param("usageStatus")
            CouponUsageStatus usageStatus
    );


    // ==========================================
    // 10. CALCULATE CUSTOMER TOTAL DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(SUM(cu.discountAmount), 0)
        FROM CouponUsage cu
        WHERE cu.customer.id = :customerId
        AND cu.usageStatus = :usageStatus
    """)
    BigDecimal sumDiscountAmountByCustomerIdAndStatus(

            @Param("customerId")
            Long customerId,

            @Param("usageStatus")
            CouponUsageStatus usageStatus
    );


    // ==========================================
    // 11. CALCULATE SYSTEM-WIDE COUPON DISCOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(SUM(cu.discountAmount), 0)
        FROM CouponUsage cu
        WHERE cu.usageStatus = :usageStatus
    """)
    BigDecimal sumDiscountAmountByStatus(

            @Param("usageStatus")
            CouponUsageStatus usageStatus
    );


    // ==========================================
    // 12. LOCK COUPON USAGE BY ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT cu
        FROM CouponUsage cu
        WHERE cu.id = :usageId
    """)
    Optional<CouponUsage> findByIdForUpdate(

            @Param("usageId")
            Long usageId
    );


    // ==========================================
    // 13. LOCK COUPON USAGE BY ORDER
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT cu
        FROM CouponUsage cu
        WHERE cu.order.id = :orderId
    """)
    Optional<CouponUsage> findByOrderIdForUpdate(

            @Param("orderId")
            Long orderId
    );


    // ==========================================
    // 14. LOCK CURRENT COUNTED COUPON USAGES
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT cu
        FROM CouponUsage cu
        WHERE cu.coupon.id = :couponId
        AND cu.usageStatus IN :statuses
        ORDER BY cu.id ASC
    """)
    List<CouponUsage> findCountedUsagesForUpdate(

            @Param("couponId")
            Long couponId,

            @Param("statuses")
            Collection<CouponUsageStatus> statuses
    );


    // ==========================================
    // 15. LOCK CURRENT CUSTOMER COUPON USAGES
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT cu
        FROM CouponUsage cu
        WHERE cu.coupon.id = :couponId
        AND cu.customer.id = :customerId
        AND cu.usageStatus IN :statuses
        ORDER BY cu.id ASC
    """)
    List<CouponUsage> findCustomerCountedUsagesForUpdate(

            @Param("couponId")
            Long couponId,

            @Param("customerId")
            Long customerId,

            @Param("statuses")
            Collection<CouponUsageStatus> statuses
    );

}