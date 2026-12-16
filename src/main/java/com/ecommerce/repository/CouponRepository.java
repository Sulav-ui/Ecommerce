package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Coupon;
import com.ecommerce.enums.DiscountType;

import jakarta.persistence.LockModeType;

@Repository
public interface CouponRepository
        extends JpaRepository<Coupon, Long> {

    // ==========================================
    // 1. COUPON CODE LOOKUP
    // ==========================================

    Optional<Coupon> findByCodeIgnoreCase(
            String code
    );

    Optional<Coupon> findByCodeIgnoreCaseAndDeletedFalse(
            String code
    );


    // ==========================================
    // 2. DUPLICATE COUPON VALIDATION
    // ==========================================

    boolean existsByCodeIgnoreCase(
            String code
    );

    boolean existsByCodeIgnoreCaseAndIdNot(
            String code,
            Long id
    );


    // ==========================================
    // 3. FIND NON-DELETED COUPON
    // ==========================================

    Optional<Coupon> findByIdAndDeletedFalse(
            Long id
    );


    // ==========================================
    // 4. GET ALL NON-DELETED COUPONS
    // ==========================================

    Page<Coupon> findByDeletedFalse(
            Pageable pageable
    );


    // ==========================================
    // 5. FILTER BY ACTIVATION STATUS
    // ==========================================

    Page<Coupon> findByActiveAndDeletedFalse(
            boolean active,
            Pageable pageable
    );


    // ==========================================
    // 6. FILTER BY DISCOUNT TYPE
    // ==========================================

    Page<Coupon> findByDiscountTypeAndDeletedFalse(
            DiscountType discountType,
            Pageable pageable
    );


    // ==========================================
    // 7. FILTER BY STATUS AND DISCOUNT TYPE
    // ==========================================

    Page<Coupon>
        findByActiveAndDiscountTypeAndDeletedFalse(
            boolean active,
            DiscountType discountType,
            Pageable pageable
    );


    // ==========================================
    // 8. FIND CURRENTLY AVAILABLE COUPONS
    // ==========================================

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.active = true
        AND c.deleted = false
        AND c.startDate <= :currentTime
        AND c.endDate > :currentTime
    """)
    Page<Coupon> findAvailableCoupons(

            @Param("currentTime")
            LocalDateTime currentTime,

            Pageable pageable
    );


    // ==========================================
    // 9. FIND AVAILABLE COUPON BY CODE
    // ==========================================

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE UPPER(c.code) = UPPER(:code)
        AND c.active = true
        AND c.deleted = false
        AND c.startDate <= :currentTime
        AND c.endDate > :currentTime
    """)
    Optional<Coupon> findAvailableCouponByCode(

            @Param("code")
            String code,

            @Param("currentTime")
            LocalDateTime currentTime
    );


    // ==========================================
    // 10. FIND EXPIRED COUPONS
    // ==========================================

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.deleted = false
        AND c.endDate <= :currentTime
    """)
    Page<Coupon> findExpiredCoupons(

            @Param("currentTime")
            LocalDateTime currentTime,

            Pageable pageable
    );


    // ==========================================
    // 11. FIND UPCOMING COUPONS
    // ==========================================

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.deleted = false
        AND c.startDate > :currentTime
    """)
    Page<Coupon> findUpcomingCoupons(

            @Param("currentTime")
            LocalDateTime currentTime,

            Pageable pageable
    );


    // ==========================================
    // 12. COUNT COUPONS
    // ==========================================

    long countByDeletedFalse();

    long countByActiveAndDeletedFalse(
            boolean active
    );

    long countByDiscountTypeAndDeletedFalse(
            DiscountType discountType
    );


    // ==========================================
    // 13. LOCK NON-DELETED COUPON BY ID
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.id = :couponId
        AND c.deleted = false
    """)
    Optional<Coupon> findByIdAndDeletedFalseForUpdate(

            @Param("couponId")
            Long couponId
    );


    // ==========================================
    // 14. LOCK COUPON BY CODE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.code = :code
        AND c.deleted = false
    """)
    Optional<Coupon> findByCodeForUpdate(

            @Param("code")
            String code
    );


    // ==========================================
    // 15. LOCK COUPON INCLUDING DELETED RECORDS
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.id = :couponId
    """)
    Optional<Coupon> findByIdForUpdate(

            @Param("couponId")
            Long couponId
    );
    
 // Find coupon by code with a database lock,
 // including soft-deleted coupons.

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("""
         SELECT c
         FROM Coupon c
         WHERE c.code = :code
         """)
 Optional<Coupon> findByCodeIncludingDeletedForUpdate(
         @Param("code") String code);

}