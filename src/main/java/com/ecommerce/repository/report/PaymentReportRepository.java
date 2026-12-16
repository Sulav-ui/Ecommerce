package com.ecommerce.repository.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Payment;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentTransactionStatus;
import com.ecommerce.enums.RefundStatus;

import com.ecommerce.projection.report.PaymentStatusProjection;
import com.ecommerce.projection.report.PaymentTransactionProjection;
import com.ecommerce.projection.report.RefundStatusProjection;

public interface PaymentReportRepository
        extends Repository<Payment, Long> {


    // ==========================================
    // 1. GET PAYMENT STATUS REPORT
    // ==========================================

    @Query("""
        SELECT
            p.paymentStatus AS paymentStatus,

            COUNT(p.id) AS paymentCount,

            COALESCE(
                SUM(p.amount), 0
            ) AS totalPaymentAmount,

            COALESCE(
                SUM(p.paidAmount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refundedAmount), 0
            ) AS totalRefundedAmount

        FROM Payment p

        WHERE p.createdAt >= :startDate

            AND p.createdAt < :endDate

            AND p.currency = :currency

        GROUP BY p.paymentStatus
        """)
    List<PaymentStatusProjection> getPaymentStatusReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 2. GET ALL-TIME PAYMENT STATUS REPORT
    // ==========================================

    @Query("""
        SELECT
            p.paymentStatus AS paymentStatus,

            COUNT(p.id) AS paymentCount,

            COALESCE(
                SUM(p.amount), 0
            ) AS totalPaymentAmount,

            COALESCE(
                SUM(p.paidAmount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refundedAmount), 0
            ) AS totalRefundedAmount

        FROM Payment p

        WHERE p.currency = :currency

        GROUP BY p.paymentStatus
        """)
    List<PaymentStatusProjection>
            getAllTimePaymentStatusReport(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 3. GET PAYMENT TRANSACTION REPORT
    // ==========================================

    @Query("""
        SELECT
            t.transactionStatus AS transactionStatus,

            COUNT(t.id) AS transactionCount,

            COALESCE(
                SUM(t.amount), 0
            ) AS totalTransactionAmount

        FROM PaymentTransaction t

        WHERE t.createdAt >= :startDate

            AND t.createdAt < :endDate

            AND t.currency = :currency

        GROUP BY t.transactionStatus
        """)
    List<PaymentTransactionProjection>
            getPaymentTransactionReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 4. GET ALL-TIME TRANSACTION REPORT
    // ==========================================

    @Query("""
        SELECT
            t.transactionStatus AS transactionStatus,

            COUNT(t.id) AS transactionCount,

            COALESCE(
                SUM(t.amount), 0
            ) AS totalTransactionAmount

        FROM PaymentTransaction t

        WHERE t.currency = :currency

        GROUP BY t.transactionStatus
        """)
    List<PaymentTransactionProjection>
            getAllTimePaymentTransactionReport(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 5. GET REFUND STATUS REPORT
    // ==========================================

    @Query("""
        SELECT
            r.refundStatus AS refundStatus,

            COUNT(r.id) AS refundCount,

            COALESCE(
                SUM(r.amount), 0
            ) AS totalRefundAmount

        FROM PaymentRefund r

        WHERE r.createdAt >= :startDate

            AND r.createdAt < :endDate

            AND r.currency = :currency

        GROUP BY r.refundStatus
        """)
    List<RefundStatusProjection> getRefundStatusReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 6. GET ALL-TIME REFUND STATUS REPORT
    // ==========================================

    @Query("""
        SELECT
            r.refundStatus AS refundStatus,

            COUNT(r.id) AS refundCount,

            COALESCE(
                SUM(r.amount), 0
            ) AS totalRefundAmount

        FROM PaymentRefund r

        WHERE r.currency = :currency

        GROUP BY r.refundStatus
        """)
    List<RefundStatusProjection>
            getAllTimeRefundStatusReport(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 7. COUNT TOTAL PAYMENTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.currency = :currency
        """)
    long countAllPayments(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 8. COUNT PAYMENTS BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.createdAt >= :startDate

            AND p.createdAt < :endDate

            AND p.currency = :currency
        """)
    long countPaymentsByDateRange(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 9. COUNT PAYMENTS BY STATUS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.paymentStatus = :paymentStatus

            AND p.currency = :currency
        """)
    long countPaymentsByStatus(

            @Param("paymentStatus")
            PaymentStatus paymentStatus,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 10. COUNT PAYMENTS BY STATUS AND DATE
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.paymentStatus = :paymentStatus

            AND p.createdAt >= :startDate

            AND p.createdAt < :endDate

            AND p.currency = :currency
        """)
    long countPaymentsByStatusAndDateRange(

            @Param("paymentStatus")
            PaymentStatus paymentStatus,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 11. COUNT PAYMENT TRANSACTIONS BY STATUS
    // ==========================================

    @Query("""
        SELECT COUNT(t.id)

        FROM PaymentTransaction t

        WHERE t.transactionStatus = :transactionStatus

            AND t.createdAt >= :startDate

            AND t.createdAt < :endDate

            AND t.currency = :currency
        """)
    long countTransactionsByStatus(

            @Param("transactionStatus")
            PaymentTransactionStatus transactionStatus,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 12. COUNT REFUNDS BY STATUS
    // ==========================================

    @Query("""
        SELECT COUNT(r.id)

        FROM PaymentRefund r

        WHERE r.refundStatus = :refundStatus

            AND r.createdAt >= :startDate

            AND r.createdAt < :endDate

            AND r.currency = :currency
        """)
    long countRefundsByStatus(

            @Param("refundStatus")
            RefundStatus refundStatus,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 13. COUNT FULLY REFUNDED PAYMENTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.paidAmount > 0

            AND p.refundedAmount >= p.paidAmount

            AND p.createdAt >= :startDate

            AND p.createdAt < :endDate

            AND p.currency = :currency
        """)
    long countFullyRefundedPayments(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 14. COUNT PARTIALLY REFUNDED PAYMENTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.paidAmount > 0

            AND p.refundedAmount > 0

            AND p.refundedAmount < p.paidAmount

            AND p.createdAt >= :startDate

            AND p.createdAt < :endDate

            AND p.currency = :currency
        """)
    long countPartiallyRefundedPayments(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 15. GET TOTAL COLLECTED PAYMENTS
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(p.paidAmount), 0
        )

        FROM Payment p

        WHERE p.paidAmount > 0

            AND p.order.placedAt >= :startDate

            AND p.order.placedAt < :endDate

            AND p.currency = :currency
        """)
    BigDecimal getTotalPaidAmount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 16. GET ALL-TIME COLLECTED PAYMENTS
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(p.paidAmount), 0
        )

        FROM Payment p

        WHERE p.paidAmount > 0

            AND p.order.placedAt IS NOT NULL

            AND p.currency = :currency
        """)
    BigDecimal getAllTimePaidAmount(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 17. GET TOTAL SUCCESSFUL REFUNDS
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(r.amount), 0
        )

        FROM PaymentRefund r

        WHERE r.refundStatus =
            com.ecommerce.enums.RefundStatus.SUCCESS

            AND r.updatedAt >= :startDate

            AND r.updatedAt < :endDate

            AND r.currency = :currency
        """)
    BigDecimal getTotalSuccessfulRefundAmount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 18. GET ALL-TIME SUCCESSFUL REFUNDS
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(r.amount), 0
        )

        FROM PaymentRefund r

        WHERE r.refundStatus =
            com.ecommerce.enums.RefundStatus.SUCCESS

            AND r.currency = :currency
        """)
    BigDecimal getAllTimeSuccessfulRefundAmount(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 19. GET OUTSTANDING REFUND AMOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(
            SUM(r.amount), 0
        )

        FROM PaymentRefund r

        WHERE r.refundStatus IN (

            com.ecommerce.enums.RefundStatus.INITIATED,

            com.ecommerce.enums.RefundStatus.PENDING
        )

            AND r.currency = :currency
        """)
    BigDecimal getOutstandingRefundAmount(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 20. COUNT COLLECTED PAYMENTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Payment p

        WHERE p.paidAmount > 0

            AND p.order.placedAt >= :startDate

            AND p.order.placedAt < :endDate

            AND p.currency = :currency
        """)
    long countCollectedPayments(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );

}