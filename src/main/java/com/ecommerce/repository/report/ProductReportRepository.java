package com.ecommerce.repository.report;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Product;

import com.ecommerce.projection.report.ProductStatisticsProjection;
import com.ecommerce.projection.report.BestSellingProductProjection;
import com.ecommerce.projection.report.InventoryStatisticsProjection;
import com.ecommerce.projection.report.InventoryReportProjection;

public interface ProductReportRepository
        extends Repository<Product, Long> {


    // ==========================================
    // 1. GET PRODUCT STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(p.id) AS totalProducts,

            COALESCE(SUM(
                CASE
                    WHEN p.active = TRUE
                    AND p.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS activeProducts,

            COALESCE(SUM(
                CASE
                    WHEN p.active = FALSE
                    AND p.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS inactiveProducts,

            COALESCE(SUM(
                CASE
                    WHEN p.is_deleted = TRUE
                    THEN 1 ELSE 0
                END
            ), 0) AS deletedProducts,

            COALESCE(SUM(
                CASE
                    WHEN i.id IS NOT NULL
                    AND p.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS productsWithInventory,

            COALESCE(SUM(
                CASE
                    WHEN i.id IS NULL
                    AND p.is_deleted = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS productsWithoutInventory,

            COALESCE(AVG(
                CASE
                    WHEN p.is_deleted = FALSE
                    THEN p.price
                END
            ), 0) AS averageProductPrice,

            COALESCE(MIN(
                CASE
                    WHEN p.is_deleted = FALSE
                    THEN p.price
                END
            ), 0) AS minimumProductPrice,

            COALESCE(MAX(
                CASE
                    WHEN p.is_deleted = FALSE
                    THEN p.price
                END
            ), 0) AS maximumProductPrice

        FROM products p

        LEFT JOIN inventory i
            ON i.product_id = p.id

        """, nativeQuery = true)
    ProductStatisticsProjection getProductStatistics();


    // ==========================================
    // 2. COUNT ALL PRODUCTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)
        FROM Product p
        """)
    long countAllProducts();


    // ==========================================
    // 3. COUNT ACTIVE PRODUCTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Product p

        WHERE p.active = true

            AND p.deleted = false
        """)
    long countActiveProducts();


    // ==========================================
    // 4. COUNT INACTIVE PRODUCTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Product p

        WHERE p.active = false

            AND p.deleted = false
        """)
    long countInactiveProducts();


    // ==========================================
    // 5. COUNT DELETED PRODUCTS
    // ==========================================

    @Query("""
        SELECT COUNT(p.id)

        FROM Product p

        WHERE p.deleted = true
        """)
    long countDeletedProducts();


    // ==========================================
    // 6. COUNT ALL CATEGORIES
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)
        FROM Category c
        """)
    long countAllCategories();


    // ==========================================
    // 7. COUNT ACTIVE CATEGORIES
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Category c

        WHERE c.active = true

            AND c.deleted = false
        """)
    long countActiveCategories();


    // ==========================================
    // 8. COUNT INACTIVE CATEGORIES
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Category c

        WHERE c.active = false

            AND c.deleted = false
        """)
    long countInactiveCategories();


    // ==========================================
    // 9. COUNT DELETED CATEGORIES
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Category c

        WHERE c.deleted = true
        """)
    long countDeletedCategories();


    // ==========================================
    // 10. GET BEST-SELLING PRODUCTS
    // ==========================================

    @Query(value = """
        SELECT
            p.id AS productId,

            p.name AS productName,

            p.sku AS sku,

            p.image_url AS imageUrl,

            SUM(oi.quantity) AS totalQuantitySold,

            COUNT(DISTINCT o.id) AS totalOrders,

            COALESCE(
                SUM(oi.subtotal), 0
            ) AS grossItemSales,

            p.active AS active,

            p.is_deleted AS deleted

        FROM order_items oi

        INNER JOIN orders o
            ON o.id = oi.order_id

        INNER JOIN products p
            ON p.id = oi.product_id

        INNER JOIN payments pay
            ON pay.order_id = o.id

        WHERE pay.paid_amount > 0

            AND pay.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        GROUP BY
            p.id,
            p.name,
            p.sku,
            p.image_url,
            p.active,
            p.is_deleted

        ORDER BY
            totalQuantitySold DESC,
            grossItemSales DESC,
            p.id ASC

        """,

        countQuery = """
        SELECT COUNT(DISTINCT oi.product_id)

        FROM order_items oi

        INNER JOIN orders o
            ON o.id = oi.order_id

        INNER JOIN products p
            ON p.id = oi.product_id

        INNER JOIN payments pay
            ON pay.order_id = o.id

        WHERE pay.paid_amount > 0

            AND pay.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """,

        nativeQuery = true)
    Page<BestSellingProductProjection>
            getBestSellingProducts(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency,

            Pageable pageable
    );


    // ==========================================
    // 11. GET ALL-TIME BEST-SELLING PRODUCTS
    // ==========================================

    @Query(value = """
        SELECT
            p.id AS productId,

            p.name AS productName,

            p.sku AS sku,

            p.image_url AS imageUrl,

            SUM(oi.quantity) AS totalQuantitySold,

            COUNT(DISTINCT o.id) AS totalOrders,

            COALESCE(
                SUM(oi.subtotal), 0
            ) AS grossItemSales,

            p.active AS active,

            p.is_deleted AS deleted

        FROM order_items oi

        INNER JOIN orders o
            ON o.id = oi.order_id

        INNER JOIN products p
            ON p.id = oi.product_id

        INNER JOIN payments pay
            ON pay.order_id = o.id

        WHERE pay.paid_amount > 0

            AND pay.currency = :currency

            AND o.placed_at IS NOT NULL

        GROUP BY
            p.id,
            p.name,
            p.sku,
            p.image_url,
            p.active,
            p.is_deleted

        ORDER BY
            totalQuantitySold DESC,
            grossItemSales DESC,
            p.id ASC

        """,

        countQuery = """
        SELECT COUNT(DISTINCT oi.product_id)

        FROM order_items oi

        INNER JOIN orders o
            ON o.id = oi.order_id

        INNER JOIN products p
            ON p.id = oi.product_id

        INNER JOIN payments pay
            ON pay.order_id = o.id

        WHERE pay.paid_amount > 0

            AND pay.currency = :currency

            AND o.placed_at IS NOT NULL

        """,

        nativeQuery = true)
    Page<BestSellingProductProjection>
            getAllTimeBestSellingProducts(

            @Param("currency")
            String currency,

            Pageable pageable
    );


    // ==========================================
    // 12. GET INVENTORY STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(i.id) AS totalInventoryRecords,

            COALESCE(SUM(
                CASE
                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity)
                         > i.low_stock_threshold
                    THEN 1 ELSE 0
                END
            ), 0) AS inStockProducts,

            COALESCE(SUM(
                CASE
                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity) > 0

                    AND
                        (i.total_quantity -
                         i.reserved_quantity)
                         <= i.low_stock_threshold

                    THEN 1 ELSE 0
                END
            ), 0) AS lowStockProducts,

            COALESCE(SUM(
                CASE
                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity) <= 0

                    THEN 1 ELSE 0
                END
            ), 0) AS outOfStockProducts,

            COALESCE(
                SUM(i.total_quantity), 0
            ) AS totalStockQuantity,

            COALESCE(
                SUM(i.reserved_quantity), 0
            ) AS reservedStockQuantity,

            COALESCE(
                SUM(
                    i.total_quantity -
                    i.reserved_quantity
                ), 0
            ) AS availableStockQuantity

        FROM inventory i

        INNER JOIN products p
            ON p.id = i.product_id

        WHERE p.is_deleted = FALSE

        """, nativeQuery = true)
    InventoryStatisticsProjection
            getInventoryStatistics();


    // ==========================================
    // 13. COUNT LOW-STOCK PRODUCTS
    // ==========================================

    @Query(value = """
        SELECT COUNT(i.id)

        FROM inventory i

        INNER JOIN products p
            ON p.id = i.product_id

        WHERE p.is_deleted = FALSE

            AND
                (i.total_quantity -
                 i.reserved_quantity) > 0

            AND
                (i.total_quantity -
                 i.reserved_quantity)
                 <= i.low_stock_threshold

        """, nativeQuery = true)
    long countLowStockProducts();


    // ==========================================
    // 14. COUNT OUT-OF-STOCK PRODUCTS
    // ==========================================

    @Query(value = """
        SELECT COUNT(i.id)

        FROM inventory i

        INNER JOIN products p
            ON p.id = i.product_id

        WHERE p.is_deleted = FALSE

            AND
                (i.total_quantity -
                 i.reserved_quantity) <= 0

        """, nativeQuery = true)
    long countOutOfStockProducts();


    // ==========================================
    // 15. GET FILTERED INVENTORY REPORT
    // ==========================================

    @Query(value = """
        SELECT
            i.id AS inventoryId,

            p.id AS productId,

            p.name AS productName,

            p.sku AS sku,

            c.name AS categoryName,

            i.total_quantity AS totalQuantity,

            i.reserved_quantity AS reservedQuantity,

            (
                i.total_quantity -
                i.reserved_quantity
            ) AS availableQuantity,

            i.low_stock_threshold AS lowStockThreshold,

            CASE

                WHEN
                    (i.total_quantity -
                     i.reserved_quantity) <= 0

                THEN 'OUT_OF_STOCK'

                WHEN
                    (i.total_quantity -
                     i.reserved_quantity)
                     <= i.low_stock_threshold

                THEN 'LOW_STOCK'

                ELSE 'IN_STOCK'

            END AS stockStatus,

            p.price AS unitSellingPrice,

            (
                i.total_quantity * p.price
            ) AS totalStockRetailValue,

            (
                (i.total_quantity -
                 i.reserved_quantity) * p.price
            ) AS availableStockRetailValue,

            p.active AS productActive,

            p.is_deleted AS productDeleted,

            i.updated_at AS updatedAt

        FROM inventory i

        INNER JOIN products p
            ON p.id = i.product_id

        INNER JOIN categories c
            ON c.id = p.category_id

        WHERE
            (
                :includeDeleted = TRUE

                OR p.is_deleted = FALSE
            )

            AND
            (
                :active IS NULL

                OR p.active = :active
            )

            AND
            (
                :categoryId IS NULL

                OR c.id = :categoryId
            )

            AND
            (
                :stockStatus IS NULL

                OR

                CASE

                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity) <= 0

                    THEN 'OUT_OF_STOCK'

                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity)
                         <= i.low_stock_threshold

                    THEN 'LOW_STOCK'

                    ELSE 'IN_STOCK'

                END = :stockStatus
            )

        ORDER BY
            availableQuantity ASC,
            p.id ASC

        """,

        countQuery = """
        SELECT COUNT(i.id)

        FROM inventory i

        INNER JOIN products p
            ON p.id = i.product_id

        INNER JOIN categories c
            ON c.id = p.category_id

        WHERE
            (
                :includeDeleted = TRUE

                OR p.is_deleted = FALSE
            )

            AND
            (
                :active IS NULL

                OR p.active = :active
            )

            AND
            (
                :categoryId IS NULL

                OR c.id = :categoryId
            )

            AND
            (
                :stockStatus IS NULL

                OR

                CASE

                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity) <= 0

                    THEN 'OUT_OF_STOCK'

                    WHEN
                        (i.total_quantity -
                         i.reserved_quantity)
                         <= i.low_stock_threshold

                    THEN 'LOW_STOCK'

                    ELSE 'IN_STOCK'

                END = :stockStatus
            )

        """,

        nativeQuery = true)
    Page<InventoryReportProjection> getInventoryReport(

            @Param("stockStatus")
            String stockStatus,

            @Param("categoryId")
            Long categoryId,

            @Param("active")
            Boolean active,

            @Param("includeDeleted")
            boolean includeDeleted,

            Pageable pageable
    );


    // ==========================================
    // 16. GET PRODUCTS BY REPORT TYPE
    // ==========================================

    @Query("""
        SELECT p

        FROM Product p

        WHERE

            (
                :reportType = 'ACTIVE'

                AND p.active = true

                AND p.deleted = false
            )

            OR

            (
                :reportType = 'INACTIVE'

                AND p.active = false

                AND p.deleted = false
            )

            OR

            (
                :reportType = 'DELETED'

                AND p.deleted = true
            )

        ORDER BY p.id ASC
        """)
    Page<Product> getProductsByReportType(

            @Param("reportType")
            String reportType,

            Pageable pageable
    );

}