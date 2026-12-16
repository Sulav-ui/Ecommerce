package com.ecommerce.repository.report;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Payment;

import com.ecommerce.projection.report.SalesReportProjection;
import com.ecommerce.projection.report.RefundSummaryProjection;


public interface SalesReportRepository
        extends Repository<Payment, Long> {


    // ==========================================
    // 1. DAILY SALES REPORT
    // ==========================================

    @Query(value = """
        SELECT
            DATE(o.placed_at) AS salesDate,

            COUNT(DISTINCT o.id) AS paidOrders,

            COALESCE(
                SUM(items.total_quantity), 0
            ) AS totalItemsSold,

            COUNT(p.id) AS successfulPayments,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS grossSales,

            COALESCE(
                SUM(o.discount_amount), 0
            ) AS totalDiscounts,

            COALESCE(
                SUM(o.shipping_charge), 0
            ) AS totalShippingCharges,

            COALESCE(
                SUM(o.tax_amount), 0
            ) AS totalTax

        FROM payments p

        INNER JOIN orders o
            ON p.order_id = o.id

        LEFT JOIN (

            SELECT
                order_id,

                SUM(quantity) AS total_quantity

            FROM order_items

            GROUP BY order_id

        ) items
            ON items.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        GROUP BY DATE(o.placed_at)

        ORDER BY DATE(o.placed_at) ASC

        """, nativeQuery = true)
    List<SalesReportProjection> getDailySalesReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 2. SALES SUMMARY BY DATE RANGE
    // ==========================================

    @Query(value = """
        SELECT
            NULL AS salesDate,

            COUNT(DISTINCT o.id) AS paidOrders,

            COALESCE(
                SUM(items.total_quantity), 0
            ) AS totalItemsSold,

            COUNT(p.id) AS successfulPayments,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS grossSales,

            COALESCE(
                SUM(o.discount_amount), 0
            ) AS totalDiscounts,

            COALESCE(
                SUM(o.shipping_charge), 0
            ) AS totalShippingCharges,

            COALESCE(
                SUM(o.tax_amount), 0
            ) AS totalTax

        FROM payments p

        INNER JOIN orders o
            ON p.order_id = o.id

        LEFT JOIN (

            SELECT
                order_id,

                SUM(quantity) AS total_quantity

            FROM order_items

            GROUP BY order_id

        ) items
            ON items.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """, nativeQuery = true)
    SalesReportProjection getSalesSummary(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 3. ALL-TIME SALES SUMMARY
    // ==========================================

    @Query(value = """
        SELECT
            NULL AS salesDate,

            COUNT(DISTINCT o.id) AS paidOrders,

            COALESCE(
                SUM(items.total_quantity), 0
            ) AS totalItemsSold,

            COUNT(p.id) AS successfulPayments,

            COALESCE(
                SUM(p.paid_amount), 0
            ) AS grossSales,

            COALESCE(
                SUM(o.discount_amount), 0
            ) AS totalDiscounts,

            COALESCE(
                SUM(o.shipping_charge), 0
            ) AS totalShippingCharges,

            COALESCE(
                SUM(o.tax_amount), 0
            ) AS totalTax

        FROM payments p

        INNER JOIN orders o
            ON p.order_id = o.id

        LEFT JOIN (

            SELECT
                order_id,

                SUM(quantity) AS total_quantity

            FROM order_items

            GROUP BY order_id

        ) items
            ON items.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at IS NOT NULL

        """, nativeQuery = true)
    SalesReportProjection getAllTimeSalesSummary(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 4. DAILY REFUND REPORT
    // ==========================================

    @Query(value = """
        SELECT
            DATE(r.updated_at) AS refundDate,

            COUNT(r.id) AS successfulRefunds,

            COALESCE(
                SUM(r.amount), 0
            ) AS totalRefunds

        FROM payment_refunds r

        WHERE r.refund_status = 'SUCCESS'

            AND r.currency = :currency

            AND r.updated_at >= :startDate

            AND r.updated_at < :endDate

        GROUP BY DATE(r.updated_at)

        ORDER BY DATE(r.updated_at) ASC

        """, nativeQuery = true)
    List<RefundSummaryProjection> getDailyRefundReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 5. REFUND SUMMARY BY DATE RANGE
    // ==========================================

    @Query(value = """
        SELECT
            NULL AS refundDate,

            COUNT(r.id) AS successfulRefunds,

            COALESCE(
                SUM(r.amount), 0
            ) AS totalRefunds

        FROM payment_refunds r

        WHERE r.refund_status = 'SUCCESS'

            AND r.currency = :currency

            AND r.updated_at >= :startDate

            AND r.updated_at < :endDate

        """, nativeQuery = true)
    RefundSummaryProjection getRefundSummary(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 6. ALL-TIME REFUND SUMMARY
    // ==========================================

    @Query(value = """
        SELECT
            NULL AS refundDate,

            COUNT(r.id) AS successfulRefunds,

            COALESCE(
                SUM(r.amount), 0
            ) AS totalRefunds

        FROM payment_refunds r

        WHERE r.refund_status = 'SUCCESS'

            AND r.currency = :currency

        """, nativeQuery = true)
    RefundSummaryProjection getAllTimeRefundSummary(

            @Param("currency")
            String currency
    );

}