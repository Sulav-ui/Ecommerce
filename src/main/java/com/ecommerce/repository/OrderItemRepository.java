package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.OrderItem;
import com.ecommerce.enums.OrderStatus;

@Repository
public interface OrderItemRepository
        extends JpaRepository<OrderItem, Long> {

    // 1. Retrieve all items belonging to an order
    List<OrderItem> findByOrderIdOrderByIdAsc(
            Long orderId);

    // 2. Retrieve a specific item belonging to an order
    Optional<OrderItem> findByIdAndOrderId(
            Long itemId,
            Long orderId);

    // 3. Retrieve a specific product within an order
    Optional<OrderItem> findByOrderIdAndProductId(
            Long orderId,
            Long productId);

    // 4. Retrieve order items associated with a product
    Page<OrderItem> findByProductId(
            Long productId,
            Pageable pageable);

    // 5. Count distinct items in an order
    long countByOrderId(Long orderId);

    // 6. Check whether a product belongs to an order
    boolean existsByOrderIdAndProductId(
            Long orderId,
            Long productId);

    // 7. Check whether a customer received a product
    boolean existsByOrderCustomerIdAndProductIdAndOrderOrderStatus(
            Long customerId,
            Long productId,
            OrderStatus orderStatus);
}