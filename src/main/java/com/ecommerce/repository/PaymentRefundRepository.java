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

import com.ecommerce.entity.PaymentRefund;
import com.ecommerce.enums.RefundStatus;

import jakarta.persistence.LockModeType;

public interface PaymentRefundRepository
        extends JpaRepository<PaymentRefund, Long> {

    // 1. Find refund by refund number

    Optional<PaymentRefund> findByRefundNumber(
            String refundNumber);


    // 2. Find refund by idempotency key

    Optional<PaymentRefund> findByIdempotencyKey(
            String idempotencyKey);


    // 3. Find refund by Stripe refund ID

    Optional<PaymentRefund> findByGatewayRefundId(
            String gatewayRefundId);


    // 4. Find all refunds belonging to a payment

    List<PaymentRefund> findByPaymentIdOrderByIdAsc(
            Long paymentId);


    // 5. Find refunds belonging to a payment transaction

    List<PaymentRefund> findByPaymentTransactionId(
            Long transactionId);


    // 6. Find refunds by payment with pagination

    Page<PaymentRefund> findByPaymentId(
            Long paymentId,
            Pageable pageable);


    // 7. Find refunds by refund status

    Page<PaymentRefund> findByRefundStatus(
            RefundStatus refundStatus,
            Pageable pageable);


    // 8. Find refunds by payment and status

    List<PaymentRefund> findByPaymentIdAndRefundStatus(
            Long paymentId,
            RefundStatus refundStatus);


    // 9. Find refund belonging to a specific payment

    Optional<PaymentRefund> findByIdAndPaymentId(
            Long refundId,
            Long paymentId);


    // 10. Check whether refunds exist in specified statuses

    boolean existsByPaymentIdAndRefundStatusIn(
            Long paymentId,
            Collection<RefundStatus> statuses);


    // 11. Count refunds belonging to a payment

    long countByPaymentId(Long paymentId);


    // 12. Count refunds by status

    long countByRefundStatus(
            RefundStatus refundStatus);


    // 13. Calculate total refund amount by payment and statuses

    @Query("""
        SELECT COALESCE(SUM(pr.amount), 0)
        FROM PaymentRefund pr
        WHERE pr.payment.id = :paymentId
        AND pr.refundStatus IN :statuses
        """)
    BigDecimal sumRefundAmountByPaymentIdAndStatuses(
            @Param("paymentId") Long paymentId,
            @Param("statuses")
            Collection<RefundStatus> statuses);


    // 14. Calculate total refund amount for a transaction

    @Query("""
        SELECT COALESCE(SUM(pr.amount), 0)
        FROM PaymentRefund pr
        WHERE pr.paymentTransaction.id = :transactionId
        AND pr.refundStatus IN :statuses
        """)
    BigDecimal sumRefundAmountByTransactionIdAndStatuses(
            @Param("transactionId") Long transactionId,
            @Param("statuses")
            Collection<RefundStatus> statuses);


    // 15. Lock refund by ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pr FROM PaymentRefund pr
        WHERE pr.id = :refundId
        """)
    Optional<PaymentRefund> findByIdForUpdate(
            @Param("refundId") Long refundId);


    // 16. Lock refund by Stripe refund ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pr FROM PaymentRefund pr
        WHERE pr.gatewayRefundId = :gatewayRefundId
        """)
    Optional<PaymentRefund> findByGatewayRefundIdForUpdate(
            @Param("gatewayRefundId") String gatewayRefundId);
    
 // ==========================================
 // SUM REFUND AMOUNTS FOR ORDER CANCELLATION
 // ==========================================

 @Query("""
         SELECT COALESCE(SUM(r.amount), 0)
         FROM PaymentRefund r
         WHERE r.payment.id = :paymentId
         AND r.refundStatus IN :statuses
         """)
 BigDecimal sumCancellationRefundAmounts(

         @Param("paymentId")
         Long paymentId,

         @Param("statuses")
         Collection<RefundStatus> statuses
 );


    // 17. Lock all refunds belonging to a payment

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pr FROM PaymentRefund pr
        WHERE pr.payment.id = :paymentId
        ORDER BY pr.id ASC
        """)
    List<PaymentRefund> findByPaymentIdForUpdate(
            @Param("paymentId") Long paymentId);

}