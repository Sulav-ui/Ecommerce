package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Wishlist;

@Repository
public interface WishlistRepository
        extends JpaRepository<Wishlist, Long> {

    // ==========================================
    // 1. GET CUSTOMER WISHLIST
    // ==========================================

    List<Wishlist> findByCustomerIdOrderByCreatedAtDesc(
            Long customerId
    );


    // ==========================================
    // 2. FIND WISHLIST ENTRY BY ID AND CUSTOMER
    // ==========================================

    Optional<Wishlist> findByIdAndCustomerId(
            Long wishlistId,
            Long customerId
    );


    // ==========================================
    // 3. FIND WISHLIST ENTRY BY CUSTOMER AND PRODUCT
    // ==========================================

    Optional<Wishlist> findByCustomerIdAndProductId(
            Long customerId,
            Long productId
    );


    // ==========================================
    // 4. CHECK IF PRODUCT EXISTS IN WISHLIST
    // ==========================================

    boolean existsByCustomerIdAndProductId(
            Long customerId,
            Long productId
    );


    // ==========================================
    // 5. COUNT CUSTOMER WISHLIST PRODUCTS
    // ==========================================

    long countByCustomerId(
            Long customerId
    );


    // ==========================================
    // 6. REMOVE PRODUCT FROM WISHLIST
    // ==========================================

    long deleteByCustomerIdAndProductId(
            Long customerId,
            Long productId
    );


    // ==========================================
    // 7. CLEAR CUSTOMER WISHLIST
    // ==========================================

    long deleteByCustomerId(
            Long customerId
    );


    // ==========================================
    // 8. COUNT CUSTOMERS INTERESTED IN A PRODUCT
    // ==========================================

    long countByProductId(
            Long productId
    );

}