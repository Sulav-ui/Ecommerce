package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Inventory;
import com.ecommerce.projection.catalog.ProductInventoryProjection;

import jakarta.persistence.LockModeType;


@Repository
public interface InventoryRepository
        extends JpaRepository<Inventory, Long> {


    // ==========================================
    // 1. CHECK INVENTORY EXISTENCE
    // ==========================================

    boolean existsByProductId(
            Long productId
    );


    // ==========================================
    // 2. RETRIEVE INVENTORY BY PRODUCT ID
    // ==========================================

    Optional<Inventory> findByProductId(
            Long productId
    );


    // ==========================================
    // 3. RETRIEVE NON-DELETED PRODUCT INVENTORY
    // ==========================================

    Page<Inventory> findByProductDeletedFalse(
            Pageable pageable
    );


    // ==========================================
    // 4. LOCK INVENTORY FOR STOCK MODIFICATIONS
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT i
            FROM Inventory i
            WHERE i.product.id = :productId
            """)
    Optional<Inventory> findByProductIdForUpdate(
            @Param("productId") Long productId
    );


    // ==========================================
    // 5. RETRIEVE LOW-STOCK PRODUCTS
    // ==========================================

    @Query("""
            SELECT i
            FROM Inventory i
            WHERE i.product.deleted = false
            AND (i.totalQuantity - i.reservedQuantity) > 0
            AND (i.totalQuantity - i.reservedQuantity)
                <= i.lowStockThreshold
            """)
    Page<Inventory> findLowStockInventory(
            Pageable pageable
    );


    // ==========================================
    // 6. RETRIEVE OUT-OF-STOCK PRODUCTS
    // ==========================================

    @Query("""
            SELECT i
            FROM Inventory i
            WHERE i.product.deleted = false
            AND (i.totalQuantity - i.reservedQuantity) = 0
            """)
    Page<Inventory> findOutOfStockInventory(
            Pageable pageable
    );


    // ==========================================
    // 7. GET INVENTORY SUMMARY FOR ONE PRODUCT
    // ==========================================

    @Query("""
            SELECT
                i.product.id AS productId,
                i.totalQuantity AS totalQuantity,
                i.reservedQuantity AS reservedQuantity,
                (i.totalQuantity - i.reservedQuantity)
                    AS availableQuantity,
                i.lowStockThreshold AS lowStockThreshold
            FROM Inventory i
            WHERE i.product.id = :productId
            """)
    Optional<ProductInventoryProjection>
            findProductInventorySummary(
                    @Param("productId") Long productId
            );


    // ==========================================
    // 8. GET BATCH PRODUCT INVENTORY SUMMARIES
    // ==========================================

    @Query("""
            SELECT
                i.product.id AS productId,
                i.totalQuantity AS totalQuantity,
                i.reservedQuantity AS reservedQuantity,
                (i.totalQuantity - i.reservedQuantity)
                    AS availableQuantity,
                i.lowStockThreshold AS lowStockThreshold
            FROM Inventory i
            WHERE i.product.id IN :productIds
            """)
    List<ProductInventoryProjection>
            findProductInventorySummaries(
                    @Param("productIds") List<Long> productIds
            );

}