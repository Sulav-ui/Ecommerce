package com.ecommerce.repository.report;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.Order;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.projection.report.OrderStatusProjection;

public interface OrderReportRepository
        extends Repository<Order, Long> {


    // ==========================================
    // 1. GET ORDER STATUS REPORT BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT
            o.orderStatus AS orderStatus,

            COUNT(o.id) AS orderCount,

            COALESCE(
                SUM(o.totalAmount), 0
            ) AS totalOrderAmount

        FROM Order o

        WHERE o.createdAt >= :startDate

            AND o.createdAt < :endDate

        GROUP BY o.orderStatus

        ORDER BY COUNT(o.id) DESC
        """)
    List<OrderStatusProjection> getOrderStatusReport(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 2. GET ALL-TIME ORDER STATUS REPORT
    // ==========================================

    @Query("""
        SELECT
            o.orderStatus AS orderStatus,

            COUNT(o.id) AS orderCount,

            COALESCE(
                SUM(o.totalAmount), 0
            ) AS totalOrderAmount

        FROM Order o

        GROUP BY o.orderStatus

        ORDER BY COUNT(o.id) DESC
        """)
    List<OrderStatusProjection> getAllTimeOrderStatusReport();


    // ==========================================
    // 3. COUNT ALL ORDERS
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)
        FROM Order o
        """)
    long countAllOrders();


    // ==========================================
    // 4. COUNT ORDERS BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.createdAt >= :startDate

            AND o.createdAt < :endDate
        """)
    long countOrdersByDateRange(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 5. COUNT ORDERS BY STATUS
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus = :orderStatus
        """)
    long countOrdersByStatus(

            @Param("orderStatus")
            OrderStatus orderStatus
    );


    // ==========================================
    // 6. COUNT ORDERS BY STATUS AND DATE RANGE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus = :orderStatus

            AND o.createdAt >= :startDate

            AND o.createdAt < :endDate
        """)
    long countOrdersByStatusAndDateRange(

            @Param("orderStatus")
            OrderStatus orderStatus,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 7. COUNT ORDERS BY MULTIPLE STATUSES
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus IN :statuses
        """)
    long countOrdersByStatuses(

            @Param("statuses")
            List<OrderStatus> statuses
    );


    // ==========================================
    // 8. COUNT MULTIPLE STATUSES BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus IN :statuses

            AND o.createdAt >= :startDate

            AND o.createdAt < :endDate
        """)
    long countOrdersByStatusesAndDateRange(

            @Param("statuses")
            List<OrderStatus> statuses,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 9. COUNT SUCCESSFULLY PAID ORDERS
    // ==========================================

    @Query(value = """
        SELECT COUNT(DISTINCT o.id)

        FROM orders o

        INNER JOIN payments p
            ON p.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """, nativeQuery = true)
    long countPaidOrders(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 10. COUNT ALL-TIME PAID ORDERS
    // ==========================================

    @Query(value = """
        SELECT COUNT(DISTINCT o.id)

        FROM orders o

        INNER JOIN payments p
            ON p.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at IS NOT NULL

        """, nativeQuery = true)
    long countAllTimePaidOrders(

            @Param("currency")
            String currency
    );


    // ==========================================
    // 11. COUNT FULLY REFUNDED ORDERS
    // ==========================================

    @Query(value = """
        SELECT COUNT(DISTINCT o.id)

        FROM orders o

        INNER JOIN payments p
            ON p.order_id = o.id

        WHERE p.paid_amount > 0

            AND p.refunded_amount >= p.paid_amount

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """, nativeQuery = true)
    long countRefundedOrders(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 12. GET TOTAL ORDER AMOUNT
    // ==========================================

    @Query("""
        SELECT COALESCE(SUM(o.totalAmount), 0)

        FROM Order o

        WHERE o.createdAt >= :startDate

            AND o.createdAt < :endDate

            AND o.currency = :currency
        """)
    BigDecimal getTotalOrderAmount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 13. GET TOTAL PAID ORDER AMOUNT
    // ==========================================

    @Query(value = """
        SELECT COALESCE(
            SUM(p.paid_amount), 0
        )

        FROM payments p

        INNER JOIN orders o
            ON o.id = p.order_id

        WHERE p.paid_amount > 0

            AND p.currency = :currency

            AND o.placed_at >= :startDate

            AND o.placed_at < :endDate

        """, nativeQuery = true)
    BigDecimal getTotalPaidOrderAmount(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate,

            @Param("currency")
            String currency
    );


    // ==========================================
    // 14. COUNT DELIVERED ORDERS BY DELIVERY DATE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus =
            com.ecommerce.enums.OrderStatus.DELIVERED

            AND o.deliveredAt >= :startDate

            AND o.deliveredAt < :endDate
        """)
    long countDeliveredOrdersByDeliveryDate(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 15. COUNT CANCELLED ORDERS BY CANCEL DATE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.orderStatus =
            com.ecommerce.enums.OrderStatus.CANCELLED

            AND o.cancelledAt >= :startDate

            AND o.cancelledAt < :endDate
        """)
    long countCancelledOrdersByCancellationDate(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 16. COUNT SHIPPED ORDERS BY SHIPPING DATE
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.shippedAt >= :startDate

            AND o.shippedAt < :endDate
        """)
    long countShippedOrdersByShippingDate(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );


    // ==========================================
    // 17. COUNT SUCCESSFULLY PLACED ORDERS
    // ==========================================

    @Query("""
        SELECT COUNT(o.id)

        FROM Order o

        WHERE o.placedAt >= :startDate

            AND o.placedAt < :endDate
        """)
    long countPlacedOrdersByPlacementDate(

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate
    );

}