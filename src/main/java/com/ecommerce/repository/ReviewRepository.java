package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Review;
import com.ecommerce.enums.ReviewStatus;
import com.ecommerce.projection.catalog.ProductRatingProjection;

import jakarta.persistence.LockModeType;


@Repository
public interface ReviewRepository
        extends JpaRepository<Review, Long> {


    // ==========================================
    // 1. DUPLICATE REVIEW PREVENTION
    // ==========================================

    boolean existsByCustomerIdAndProductId(
            Long customerId,
            Long productId
    );


    boolean existsByCustomerIdAndProductIdAndDeletedFalse(
            Long customerId,
            Long productId
    );


    // ==========================================
    // 2. FIND EXISTING REVIEW
    // ==========================================

    Optional<Review> findByCustomerIdAndProductId(
            Long customerId,
            Long productId
    );


    Optional<Review> findByIdAndDeletedFalse(
            Long reviewId
    );


    // ==========================================
    // 3. CUSTOMER REVIEW OWNERSHIP
    // ==========================================

    Optional<Review> findByIdAndCustomerIdAndDeletedFalse(
            Long reviewId,
            Long customerId
    );


    Optional<Review> findByCustomerIdAndProductIdAndDeletedFalse(
            Long customerId,
            Long productId
    );


    // ==========================================
    // 4. CUSTOMER REVIEW HISTORY
    // ==========================================

    Page<Review> findByCustomerIdAndDeletedFalse(
            Long customerId,
            Pageable pageable
    );


    Page<Review> findByCustomerIdAndReviewStatusAndDeletedFalse(
            Long customerId,
            ReviewStatus reviewStatus,
            Pageable pageable
    );


    // ==========================================
    // 5. PUBLIC PRODUCT REVIEWS
    // ==========================================

    Page<Review> findByProductIdAndReviewStatusAndDeletedFalse(
            Long productId,
            ReviewStatus reviewStatus,
            Pageable pageable
    );


    Page<Review> findByProductIdAndRatingAndReviewStatusAndDeletedFalse(
            Long productId,
            int rating,
            ReviewStatus reviewStatus,
            Pageable pageable
    );


    Optional<Review> findByIdAndProductIdAndReviewStatusAndDeletedFalse(
            Long reviewId,
            Long productId,
            ReviewStatus reviewStatus
    );


    // ==========================================
    // 6. ADMINISTRATOR REVIEW MANAGEMENT
    // ==========================================

    Page<Review> findByDeletedFalse(
            Pageable pageable
    );


    Page<Review> findByReviewStatusAndDeletedFalse(
            ReviewStatus reviewStatus,
            Pageable pageable
    );


    Page<Review> findByProductIdAndDeletedFalse(
            Long productId,
            Pageable pageable
    );


    // ==========================================
    // 7. REVIEW COUNT
    // ==========================================

    long countByCustomerIdAndDeletedFalse(
            Long customerId
    );


    long countByProductIdAndReviewStatusAndDeletedFalse(
            Long productId,
            ReviewStatus reviewStatus
    );


    long countByReviewStatusAndDeletedFalse(
            ReviewStatus reviewStatus
    );


    long countByProductIdAndRatingAndReviewStatusAndDeletedFalse(
            Long productId,
            int rating,
            ReviewStatus reviewStatus
    );


    // ==========================================
    // 8. CALCULATE AVERAGE PRODUCT RATING
    // ==========================================

    @Query("""
            SELECT AVG(r.rating)
            FROM Review r
            WHERE r.product.id = :productId
            AND r.reviewStatus = :reviewStatus
            AND r.deleted = false
            """)
    Double calculateAverageRating(

            @Param("productId") Long productId,

            @Param("reviewStatus") ReviewStatus reviewStatus
    );


    // ==========================================
    // 9. CALCULATE RATING DISTRIBUTION
    // ==========================================

    @Query("""
            SELECT r.rating, COUNT(r.id)
            FROM Review r
            WHERE r.product.id = :productId
            AND r.reviewStatus = :reviewStatus
            AND r.deleted = false
            GROUP BY r.rating
            ORDER BY r.rating DESC
            """)
    List<Object[]> findRatingDistribution(

            @Param("productId") Long productId,

            @Param("reviewStatus") ReviewStatus reviewStatus
    );


    // ==========================================
    // 10. LOCK REVIEW FOR ADMIN UPDATE
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM Review r
            WHERE r.id = :reviewId
            AND r.deleted = false
            """)
    Optional<Review> findByIdForUpdate(
            @Param("reviewId") Long reviewId
    );


    // ==========================================
    // 11. LOCK CUSTOMER-OWNED REVIEW
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM Review r
            WHERE r.id = :reviewId
            AND r.customer.id = :customerId
            AND r.deleted = false
            """)
    Optional<Review> findByIdAndCustomerIdForUpdate(

            @Param("reviewId") Long reviewId,

            @Param("customerId") Long customerId
    );


    // ==========================================
    // 12. LOCK EXISTING REVIEW FOR RESTORATION
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM Review r
            WHERE r.customer.id = :customerId
            AND r.product.id = :productId
            """)
    Optional<Review> findByCustomerIdAndProductIdForUpdate(

            @Param("customerId") Long customerId,

            @Param("productId") Long productId
    );


    // ==========================================
    // 13. GET RATING SUMMARY FOR ONE PRODUCT
    // ==========================================

    @Query("""
            SELECT
                r.product.id AS productId,
                AVG(r.rating) AS averageRating,
                COUNT(r.id) AS totalReviews
            FROM Review r
            WHERE r.product.id = :productId
            AND r.reviewStatus = :reviewStatus
            AND r.deleted = false
            GROUP BY r.product.id
            """)
    Optional<ProductRatingProjection> findProductRatingSummary(

            @Param("productId") Long productId,

            @Param("reviewStatus") ReviewStatus reviewStatus
    );


    // ==========================================
    // 14. GET BATCH PRODUCT RATING SUMMARIES
    // ==========================================

    @Query("""
            SELECT
                r.product.id AS productId,
                AVG(r.rating) AS averageRating,
                COUNT(r.id) AS totalReviews
            FROM Review r
            WHERE r.product.id IN :productIds
            AND r.reviewStatus = :reviewStatus
            AND r.deleted = false
            GROUP BY r.product.id
            """)
    List<ProductRatingProjection> findProductRatingSummaries(

            @Param("productIds") List<Long> productIds,

            @Param("reviewStatus") ReviewStatus reviewStatus
    );

}