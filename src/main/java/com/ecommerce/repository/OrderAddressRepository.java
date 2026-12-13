package com.ecommerce.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.OrderAddress;

@Repository
public interface OrderAddressRepository
        extends JpaRepository<OrderAddress, Long> {

    // 1. Retrieve shipping address associated with an order
    Optional<OrderAddress> findByOrderId(
            Long orderId);

    // 2. Check whether an order has a shipping address
    boolean existsByOrderId(
            Long orderId);

    // 3. Retrieve shipping address for a customer-owned order
    Optional<OrderAddress> findByOrderIdAndOrderCustomerId(
            Long orderId,
            Long customerId);
}