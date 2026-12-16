package com.ecommerce.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Customer;
import com.ecommerce.projection.report.CustomerPurchaseStatisticsProjection;


public interface CustomerPurchaseRepository
        extends Repository<Customer, Long> {


    // ==========================================
    // 1. PURCHASE STATISTICS FOR MULTIPLE CUSTOMERS
    // ==========================================

    @Query(value = """
        SELECT

            c.id AS customerId,

            COUNT(o.id) AS totalOrders,

            COALESCE(
                SUM(
                    CASE
                        WHEN o.order_status = 'DELIVERED'
                        THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS deliveredOrders,

            COALESCE(
                SUM(
                    CASE
                        WHEN o.order_status = 'CANCELLED'
                        THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS cancelledOrders,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refunded_amount), 0
            ) AS totalRefundedAmount,

            MAX(o.placed_at) AS lastOrderDate

        FROM customers c

        LEFT JOIN orders o
            ON o.customer_id = c.id
            AND o.placed_at IS NOT NULL

        LEFT JOIN payments p
            ON p.order_id = o.id
            AND p.currency = :currency

        WHERE c.id IN (:customerIds)

            AND c.role = 'CUSTOMER'

        GROUP BY c.id

        """, nativeQuery = true)
    List<CustomerPurchaseStatisticsProjection>
            findPurchaseStatisticsByCustomerIds(

                    @Param("customerIds")
                    List<Long> customerIds,

                    @Param("currency")
                    String currency
            );


    // ==========================================
    // 2. PURCHASE STATISTICS FOR ONE CUSTOMER
    // ==========================================

    @Query(value = """
        SELECT

            c.id AS customerId,

            COUNT(o.id) AS totalOrders,

            COALESCE(
                SUM(
                    CASE
                        WHEN o.order_status = 'DELIVERED'
                        THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS deliveredOrders,

            COALESCE(
                SUM(
                    CASE
                        WHEN o.order_status = 'CANCELLED'
                        THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS cancelledOrders,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS totalPaidAmount,

            COALESCE(
                SUM(p.refunded_amount), 0
            ) AS totalRefundedAmount,

            MAX(o.placed_at) AS lastOrderDate

        FROM customers c

        LEFT JOIN orders o
            ON o.customer_id = c.id
            AND o.placed_at IS NOT NULL

        LEFT JOIN payments p
            ON p.order_id = o.id
            AND p.currency = :currency

        WHERE c.id = :customerId

            AND c.role = 'CUSTOMER'

        GROUP BY c.id

        """, nativeQuery = true)
    Optional<CustomerPurchaseStatisticsProjection>
            findPurchaseStatisticsByCustomerId(

                    @Param("customerId")
                    Long customerId,

                    @Param("currency")
                    String currency
            );

}