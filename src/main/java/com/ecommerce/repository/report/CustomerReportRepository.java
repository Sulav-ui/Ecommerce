package com.ecommerce.repository.report;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Customer;

import com.ecommerce.projection.report.CustomerStatisticsProjection;
import com.ecommerce.projection.report.CustomerPurchaseProjection;
import com.ecommerce.projection.report.TopCustomerProjection;

public interface CustomerReportRepository
        extends Repository<Customer, Long> {


    // ==========================================
    // 1. GET CUSTOMER STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(c.id) AS totalCustomers,

            COALESCE(SUM(
                CASE
                    WHEN c.active = TRUE
                    THEN 1 ELSE 0
                END
            ), 0) AS activeCustomers,

            COALESCE(SUM(
                CASE
                    WHEN c.active = FALSE
                    THEN 1 ELSE 0
                END
            ), 0) AS inactiveCustomers,

            COALESCE(SUM(
                CASE
                    WHEN c.created_at >= :startDate
                    AND c.created_at < :endDate
                    THEN 1 ELSE 0
                END
            ), 0) AS newCustomers

        FROM customers c

        WHERE c.role = 'CUSTOMER'

        """, nativeQuery = true)
    CustomerStatisticsProjection getCustomerStatistics(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 2. COUNT ALL CUSTOMERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER
        """)
    long countAllCustomers();


    // ==========================================
    // 3. COUNT ACTIVE CUSTOMERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER

            AND c.active = true
        """)
    long countActiveCustomers();


    // ==========================================
    // 4. COUNT INACTIVE CUSTOMERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER

            AND c.active = false
        """)
    long countInactiveCustomers();


    // ==========================================
    // 5. COUNT NEW CUSTOMERS
    // ==========================================

    @Query("""
        SELECT COUNT(c.id)

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER

            AND c.createdAt >= :startDate

            AND c.createdAt < :endDate
        """)
    long countNewCustomers(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 6. GET CUSTOMER PURCHASING STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(customer_sales.customer_id)
                AS purchasingCustomers,

            COALESCE(SUM(
                CASE
                    WHEN customer_sales.paid_orders >= 2
                    THEN 1 ELSE 0
                END
            ), 0) AS repeatCustomers,

            COALESCE(
                SUM(customer_sales.paid_orders), 0
            ) AS totalPaidOrders,

            COALESCE(
                SUM(customer_sales.total_spending), 0
            ) AS totalCustomerSpending

        FROM (

            SELECT
                c.id AS customer_id,

                COUNT(DISTINCT o.id)
                    AS paid_orders,

                SUM(p.paid_amount)
                    AS total_spending

            FROM customers c

            INNER JOIN orders o
                ON o.customer_id = c.id

            INNER JOIN payments p
                ON p.order_id = o.id

            WHERE c.role = 'CUSTOMER'

                AND p.paid_amount > 0

                AND p.currency = :currency

                AND o.placed_at >= :startDate

                AND o.placed_at < :endDate

            GROUP BY c.id

        ) customer_sales

        """, nativeQuery = true)
    CustomerPurchaseProjection getCustomerPurchaseStatistics(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 7. GET ALL-TIME PURCHASING STATISTICS
    // ==========================================

    @Query(value = """
        SELECT
            COUNT(customer_sales.customer_id)
                AS purchasingCustomers,

            COALESCE(SUM(
                CASE
                    WHEN customer_sales.paid_orders >= 2
                    THEN 1 ELSE 0
                END
            ), 0) AS repeatCustomers,

            COALESCE(
                SUM(customer_sales.paid_orders), 0
            ) AS totalPaidOrders,

            COALESCE(
                SUM(customer_sales.total_spending), 0
            ) AS totalCustomerSpending

        FROM (

            SELECT
                c.id AS customer_id,

                COUNT(DISTINCT o.id)
                    AS paid_orders,

                SUM(p.paid_amount)
                    AS total_spending

            FROM customers c

            INNER JOIN orders o
                ON o.customer_id = c.id

            INNER JOIN payments p
                ON p.order_id = o.id

            WHERE c.role = 'CUSTOMER'

                AND p.paid_amount > 0

                AND p.currency = :currency

                AND o.placed_at IS NOT NULL

            GROUP BY c.id

        ) customer_sales

        """, nativeQuery = true)
    CustomerPurchaseProjection
            getAllTimeCustomerPurchaseStatistics(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 8. GET TOP CUSTOMERS BY DATE RANGE
    // ==========================================

    @Query(value = """
        SELECT
            c.id AS customerId,

            c.first_name AS firstName,

            c.last_name AS lastName,

            c.email AS email,

            c.active AS active,

            COUNT(DISTINCT o.id)
                AS totalPaidOrders,

            COALESCE(SUM(
                CASE
                    WHEN o.order_status = 'DELIVERED'
                    THEN 1 ELSE 0
                END
            ), 0) AS deliveredOrders,

            COALESCE(
                SUM(items.total_quantity), 0
            ) AS totalItemsPurchased,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refunded_amount), 0
            ) AS totalRefundedAmount,

            MIN(o.placed_at) AS firstOrderDate,

            MAX(o.placed_at) AS lastOrderDate

        FROM customers c

        INNER JOIN orders o
            ON o.customer_id = c.id

        INNER JOIN payments p
            ON p.order_id = o.id

        LEFT JOIN (

            SELECT
                order_id,

                SUM(quantity) AS total_quantity

            FROM order_items

            GROUP BY order_id

        ) items
            ON items.order_id = o.id

        WHERE c.role = 'CUSTOMER'

            AND p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        GROUP BY
            c.id,
            c.first_name,
            c.last_name,
            c.email,
            c.active

        ORDER BY
            totalPaidAmount DESC,
            totalPaidOrders DESC,
            c.id ASC

        """,

        countQuery = """
        SELECT COUNT(DISTINCT c.id)

        FROM customers c

        INNER JOIN orders o
            ON o.customer_id = c.id

        INNER JOIN payments p
            ON p.order_id = o.id

        WHERE c.role = 'CUSTOMER'

            AND p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """,

        nativeQuery = true)
    Page<TopCustomerProjection> getTopCustomers(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency,

            Pageable pageable
    );


    // ==========================================
    // 9. GET ALL-TIME TOP CUSTOMERS
    // ==========================================

    @Query(value = """
        SELECT
            c.id AS customerId,

            c.first_name AS firstName,

            c.last_name AS lastName,

            c.email AS email,

            c.active AS active,

            COUNT(DISTINCT o.id)
                AS totalPaidOrders,

            COALESCE(SUM(
                CASE
                    WHEN o.order_status = 'DELIVERED'
                    THEN 1 ELSE 0
                END
            ), 0) AS deliveredOrders,

            COALESCE(
                SUM(items.total_quantity), 0
            ) AS totalItemsPurchased,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refunded_amount), 0
            ) AS totalRefundedAmount,

            MIN(o.placed_at) AS firstOrderDate,

            MAX(o.placed_at) AS lastOrderDate

        FROM customers c

        INNER JOIN orders o
            ON o.customer_id = c.id

        INNER JOIN payments p
            ON p.order_id = o.id

        LEFT JOIN (

            SELECT
                order_id,

                SUM(quantity) AS total_quantity

            FROM order_items

            GROUP BY order_id

        ) items
            ON items.order_id = o.id

        WHERE c.role = 'CUSTOMER'

            AND p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at IS NOT NULL

        GROUP BY
            c.id,
            c.first_name,
            c.last_name,
            c.email,
            c.active

        ORDER BY
            totalPaidAmount DESC,
            totalPaidOrders DESC,
            c.id ASC

        """,

        countQuery = """
        SELECT COUNT(DISTINCT c.id)

        FROM customers c

        INNER JOIN orders o
            ON o.customer_id = c.id

        INNER JOIN payments p
            ON p.order_id = o.id

        WHERE c.role = 'CUSTOMER'

            AND p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at IS NOT NULL

        """,

        nativeQuery = true)
    Page<TopCustomerProjection> getAllTimeTopCustomers(

            @Param("currency")
            String currency,

            Pageable pageable
    );


    // ==========================================
    // 10. GET FILTERED CUSTOMER RECORDS
    // ==========================================

    @Query("""
        SELECT c

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER

            AND (
                :active IS NULL

                OR c.active = :active
            )

        ORDER BY c.createdAt DESC, c.id DESC
        """)
    Page<Customer> getCustomersByActiveStatus(

            @Param("active")
            Boolean active,

            Pageable pageable
    );


    // ==========================================
    // 11. GET NEW CUSTOMER RECORDS
    // ==========================================

    @Query("""
        SELECT c

        FROM Customer c

        WHERE c.role =
            com.ecommerce.enums.Role.CUSTOMER

            AND c.createdAt >= :startDate

            AND c.createdAt < :endDate

        ORDER BY c.createdAt DESC, c.id DESC
        """)
    Page<Customer> getNewCustomers(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            Pageable pageable
    );

}