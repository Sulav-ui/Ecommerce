package com.ecommerce.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.PaymentTransaction;
import com.ecommerce.enums.PaymentTransactionStatus;

import jakarta.persistence.LockModeType;

public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Long> {

    // 1. Find transaction by transaction number

    Optional<PaymentTransaction> findByTransactionNumber(
            String transactionNumber);


    // 2. Find all transactions for a payment

    List<PaymentTransaction> findByPaymentIdOrderByAttemptNumberAsc(
            Long paymentId);


    // 3. Find latest transaction for a payment

    Optional<PaymentTransaction>
            findFirstByPaymentIdOrderByAttemptNumberDesc(
                    Long paymentId);


    // 4. Find transaction by idempotency key

    Optional<PaymentTransaction> findByIdempotencyKey(
            String idempotencyKey);


    // 5. Find transaction by Stripe PaymentIntent ID

    Optional<PaymentTransaction> findByGatewayPaymentIntentId(
            String gatewayPaymentIntentId);


    // 6. Find transaction by Stripe charge ID

    Optional<PaymentTransaction> findByGatewayChargeId(
            String gatewayChargeId);


    // 7. Find transaction by payment and attempt number

    Optional<PaymentTransaction> findByPaymentIdAndAttemptNumber(
            Long paymentId,
            int attemptNumber);


    // 8. Find transactions by payment and status

    List<PaymentTransaction> findByPaymentIdAndTransactionStatus(
            Long paymentId,
            PaymentTransactionStatus transactionStatus);


    // 9. Check whether a successful transaction exists

    boolean existsByPaymentIdAndTransactionStatus(
            Long paymentId,
            PaymentTransactionStatus transactionStatus);


    // 10. Check whether a transaction exists
    //     in any of the specified statuses

    boolean existsByPaymentIdAndTransactionStatusIn(
            Long paymentId,
            Collection<PaymentTransactionStatus> statuses);


    // 11. Count payment attempts

    long countByPaymentId(Long paymentId);


    // 12. Find transactions by status with pagination

    Page<PaymentTransaction> findByTransactionStatus(
            PaymentTransactionStatus transactionStatus,
            Pageable pageable);


    // 13. Find transactions by payment with pagination

    Page<PaymentTransaction> findByPaymentId(
            Long paymentId,
            Pageable pageable);


    // 14. Find transaction belonging to a specific payment

    Optional<PaymentTransaction> findByIdAndPaymentId(
            Long transactionId,
            Long paymentId);


    // 15. Lock transaction by ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pt FROM PaymentTransaction pt
        WHERE pt.id = :transactionId
        """)
    Optional<PaymentTransaction> findByIdForUpdate(
            @Param("transactionId") Long transactionId);


    // 16. Lock transaction by Stripe PaymentIntent ID

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pt FROM PaymentTransaction pt
        WHERE pt.gatewayPaymentIntentId = :paymentIntentId
        """)
    Optional<PaymentTransaction> findByGatewayPaymentIntentIdForUpdate(
            @Param("paymentIntentId") String paymentIntentId);


    // 17. Lock all transactions belonging to a payment

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pt FROM PaymentTransaction pt
        WHERE pt.payment.id = :paymentId
        ORDER BY pt.attemptNumber ASC
        """)
    List<PaymentTransaction> findByPaymentIdForUpdate(
            @Param("paymentId") Long paymentId);

}