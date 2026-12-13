package com.ecommerce.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Order;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface OrderRepository
        extends JpaRepository<Order, Long> {

    // 1. Find order using unique order number
    Optional<Order> findByOrderNumber(
            String orderNumber);

    // 2. Check whether order number already exists
    boolean existsByOrderNumber(
            String orderNumber);

    // 3. Retrieve customer's order history
    Page<Order> findByCustomerId(
            Long customerId,
            Pageable pageable);

    // 4. Retrieve specific customer-owned order
    Optional<Order> findByIdAndCustomerId(
            Long orderId,
            Long customerId);

    // 5. Retrieve customer-owned order by order number
    Optional<Order> findByOrderNumberAndCustomerId(
            String orderNumber,
            Long customerId);

    // 6. Filter customer's orders by order status
    Page<Order> findByCustomerIdAndOrderStatus(
            Long customerId,
            OrderStatus orderStatus,
            Pageable pageable);

    // 7. Filter all orders by order status
    Page<Order> findByOrderStatus(
            OrderStatus orderStatus,
            Pageable pageable);

    // 8. Filter all orders by payment status
    Page<Order> findByPaymentStatus(
            PaymentStatus paymentStatus,
            Pageable pageable);

    // 9. Filter by order status and payment status
    Page<Order> findByOrderStatusAndPaymentStatus(
            OrderStatus orderStatus,
            PaymentStatus paymentStatus,
            Pageable pageable);

    // 10. Count customer's orders
    long countByCustomerId(Long customerId);

    // 11. Count orders by status
    long countByOrderStatus(OrderStatus orderStatus);

    // 12. Lock order for administrative/payment updates
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :orderId")
    Optional<Order> findByIdForUpdate(
            @Param("orderId") Long orderId);

    // 13. Lock customer-owned order for updates
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o FROM Order o
            WHERE o.id = :orderId
            AND o.customer.id = :customerId
            """)
    Optional<Order> findByIdAndCustomerIdForUpdate(
            @Param("orderId") Long orderId,
            @Param("customerId") Long customerId);
    
 // Retrieve existing checkout attempt
    Optional<Order> findByCustomerIdAndIdempotencyKey(
            Long customerId,
            String idempotencyKey);
}

