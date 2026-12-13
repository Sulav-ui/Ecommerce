package com.ecommerce.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Inventory;

import jakarta.persistence.LockModeType;

@Repository
public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {

    // Check whether inventory exists for a product
    boolean existsByProductId(Long productId);

    // Retrieve inventory by product ID
    Optional<Inventory> findByProductId(Long productId);

    // Retrieve inventory for non-deleted products
    Page<Inventory> findByProductDeletedFalse(
            Pageable pageable);

    // Retrieve and lock inventory for stock modifications
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i FROM Inventory i
            WHERE i.product.id = :productId
            """)
    Optional<Inventory> findByProductIdForUpdate(
            @Param("productId") Long productId);

    // Retrieve low-stock products
    @Query("""
            SELECT i FROM Inventory i
            WHERE i.product.deleted = false
            AND (i.totalQuantity - i.reservedQuantity) > 0
            AND (i.totalQuantity - i.reservedQuantity)
                <= i.lowStockThreshold
            """)
    Page<Inventory> findLowStockInventory(
            Pageable pageable);

    // Retrieve out-of-stock products
    @Query("""
            SELECT i FROM Inventory i
            WHERE i.product.deleted = false
            AND (i.totalQuantity - i.reservedQuantity) = 0
            """)
    Page<Inventory> findOutOfStockInventory(
            Pageable pageable);
}