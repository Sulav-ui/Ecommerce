package com.ecommerce.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Payment;
import com.ecommerce.enums.PaymentStatus;

import jakarta.persistence.LockModeType;

public interface PaymentRepository
        extends JpaRepository<Payment, Long> {

    // 1. Find payment by payment number

    Optional<Payment> findByPaymentNumber(
            String paymentNumber);


    // 2. Find payment associated with an order

    Optional<Payment> findByOrderId(Long orderId);


    // 3. Check whether payment exists for an order

    boolean existsByOrderId(Long orderId);


    // 4. Check whether payment number exists

    boolean existsByPaymentNumber(
            String paymentNumber);


    // 5. Find payments belonging to a customer

    Page<Payment> findByOrderCustomerId(
            Long customerId,
            Pageable pageable);


    // 6. Find payment by ID and customer ownership

    Optional<Payment> findByIdAndOrderCustomerId(
            Long paymentId,
            Long customerId);


    // 7. Find payment by order and customer ownership

    Optional<Payment> findByOrderIdAndOrderCustomerId(
            Long orderId,
            Long customerId);


    // 8. Find payments by payment status

    Page<Payment> findByPaymentStatus(
            PaymentStatus paymentStatus,
            Pageable pageable);


    // 9. Find customer payments by payment status

    Page<Payment> findByOrderCustomerIdAndPaymentStatus(
            Long customerId,
            PaymentStatus paymentStatus,
            Pageable pageable);


    // 10. Count payments by payment status

    long countByPaymentStatus(
            PaymentStatus paymentStatus);


    // 11. Lock payment by ID for update

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM Payment p
        WHERE p.id = :paymentId
        """)
    Optional<Payment> findByIdForUpdate(
            @Param("paymentId") Long paymentId);


    // 12. Lock payment by order ID for update

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p FROM Payment p
        WHERE p.order.id = :orderId
        """)
    Optional<Payment> findByOrderIdForUpdate(
            @Param("orderId") Long orderId);
    

}