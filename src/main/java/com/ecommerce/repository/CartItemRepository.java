package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.CartItem;

@Repository
public interface CartItemRepository
        extends JpaRepository<CartItem, Long> {

    List<CartItem> findByCartIdOrderByIdAsc(Long cartId);

    Optional<CartItem> findByCartIdAndProductId(
            Long cartId, Long productId);

    Optional<CartItem> findByIdAndCartId(
            Long itemId, Long cartId);

    void deleteByCartId(Long cartId);

    long countByCartId(Long cartId);
}