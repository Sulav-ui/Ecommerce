package com.ecommerce.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.Shipment;

import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;

import jakarta.persistence.LockModeType;

@Repository
public interface ShipmentRepository extends
        JpaRepository<Shipment, Long>,
        JpaSpecificationExecutor<Shipment> {

    // ==========================================
    // 1. FIND SHIPMENT BY ORDER ID
    // ==========================================

    Optional<Shipment> findByOrderId(
            Long orderId);


    // ==========================================
    // 2. FIND SHIPMENT BY SHIPMENT NUMBER
    // ==========================================

    Optional<Shipment> findByShipmentNumber(
            String shipmentNumber);


    // ==========================================
    // 3. CHECK WHETHER ORDER HAS SHIPMENT
    // ==========================================

    boolean existsByOrderId(
            Long orderId);


    // ==========================================
    // 4. CHECK SHIPMENT NUMBER
    // ==========================================

    boolean existsByShipmentNumber(
            String shipmentNumber);


    // ==========================================
    // 5. FIND SHIPMENT BY CARRIER AND TRACKING
    // ==========================================

    Optional<Shipment> findByShippingCarrierAndTrackingNumber(

            ShippingCarrier shippingCarrier,

            String trackingNumber);


    // ==========================================
    // 6. CHECK DUPLICATE TRACKING NUMBER
    // ==========================================

    boolean existsByShippingCarrierAndTrackingNumber(

            ShippingCarrier shippingCarrier,

            String trackingNumber);


    // ==========================================
    // 7. CHECK DUPLICATE TRACKING NUMBER
    // EXCLUDING CURRENT SHIPMENT
    // ==========================================

    boolean existsByShippingCarrierAndTrackingNumberAndIdNot(

            ShippingCarrier shippingCarrier,

            String trackingNumber,

            Long shipmentId);


    // ==========================================
    // 8. FIND CUSTOMER SHIPMENTS
    // ==========================================

    Page<Shipment> findByOrderCustomerId(

            Long customerId,

            Pageable pageable);


    // ==========================================
    // 9. FIND CUSTOMER SHIPMENTS BY STATUS
    // ==========================================

    Page<Shipment> findByOrderCustomerIdAndShipmentStatus(

            Long customerId,

            ShipmentStatus shipmentStatus,

            Pageable pageable);


    // ==========================================
    // 10. FIND CUSTOMER-OWNED SHIPMENT
    // ==========================================

    Optional<Shipment> findByIdAndOrderCustomerId(

            Long shipmentId,

            Long customerId);


    // ==========================================
    // 11. FIND CUSTOMER SHIPMENT BY ORDER
    // ==========================================

    Optional<Shipment> findByOrderIdAndOrderCustomerId(

            Long orderId,

            Long customerId);


    // ==========================================
    // 12. FIND CUSTOMER SHIPMENT BY NUMBER
    // ==========================================

    Optional<Shipment>
            findByShipmentNumberAndOrderCustomerId(

                    String shipmentNumber,

                    Long customerId);


    // ==========================================
    // 13. FIND SHIPMENTS BY STATUS
    // ==========================================

    Page<Shipment> findByShipmentStatus(

            ShipmentStatus shipmentStatus,

            Pageable pageable);


    // ==========================================
    // 14. FIND SHIPMENTS BY CARRIER
    // ==========================================

    Page<Shipment> findByShippingCarrier(

            ShippingCarrier shippingCarrier,

            Pageable pageable);


    // ==========================================
    // 15. FIND SHIPMENTS BY STATUS AND CARRIER
    // ==========================================

    Page<Shipment> findByShipmentStatusAndShippingCarrier(

            ShipmentStatus shipmentStatus,

            ShippingCarrier shippingCarrier,

            Pageable pageable);


    // ==========================================
    // 16. FIND SHIPMENTS BY CREATION DATE RANGE
    // ==========================================

    Page<Shipment>
            findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(

                    LocalDateTime startDate,

                    LocalDateTime endDate,

                    Pageable pageable);


    // ==========================================
    // 17. FIND DELAYED SHIPMENTS
    // ==========================================

    @Query("""
        SELECT s
        FROM Shipment s
        WHERE s.estimatedDeliveryDate < :currentDate
          AND s.shipmentStatus NOT IN :excludedStatuses
        """)
    Page<Shipment> findDelayedShipments(

            @Param("currentDate")
            LocalDate currentDate,

            @Param("excludedStatuses")
            java.util.Collection<ShipmentStatus> excludedStatuses,

            Pageable pageable);


    // ==========================================
    // 18. FIND SHIPMENTS WITH FAILED DELIVERIES
    // ==========================================

    Page<Shipment> findByDeliveryAttemptsGreaterThan(

            int deliveryAttempts,

            Pageable pageable);


    // ==========================================
    // 19. FIND SHIPMENTS AWAITING DISPATCH
    // INCLUDING PAID CANCELLATION PROTECTION
    // ==========================================

    @Query(
        value = """
            SELECT s
            FROM Shipment s
            JOIN s.order o
            WHERE s.shipmentStatus = :shipmentStatus

              AND o.orderStatus =
                    com.ecommerce.enums.OrderStatus.PROCESSING

              AND o.paymentStatus =
                    com.ecommerce.enums.PaymentStatus.SUCCESS

              AND s.shippingCarrier IS NOT NULL

              AND s.trackingNumber IS NOT NULL

              AND TRIM(s.trackingNumber) <> ''

              AND (
                    s.shippingCarrier <> :otherCarrier
                    OR (
                        s.carrierName IS NOT NULL
                        AND TRIM(s.carrierName) <> ''
                    )
              )

              AND NOT EXISTS (
                    SELECT oc.id
                    FROM OrderCancellation oc
                    WHERE oc.order.id = o.id
                      AND oc.dispatchBlocked = true
              )
            """,

        countQuery = """
            SELECT COUNT(s)
            FROM Shipment s
            JOIN s.order o
            WHERE s.shipmentStatus = :shipmentStatus

              AND o.orderStatus =
                    com.ecommerce.enums.OrderStatus.PROCESSING

              AND o.paymentStatus =
                    com.ecommerce.enums.PaymentStatus.SUCCESS

              AND s.shippingCarrier IS NOT NULL

              AND s.trackingNumber IS NOT NULL

              AND TRIM(s.trackingNumber) <> ''

              AND (
                    s.shippingCarrier <> :otherCarrier
                    OR (
                        s.carrierName IS NOT NULL
                        AND TRIM(s.carrierName) <> ''
                    )
              )

              AND NOT EXISTS (
                    SELECT oc.id
                    FROM OrderCancellation oc
                    WHERE oc.order.id = o.id
                      AND oc.dispatchBlocked = true
              )
            """
    )
    Page<Shipment> findShipmentsReadyForDispatch(

            @Param("shipmentStatus")
            ShipmentStatus shipmentStatus,

            @Param("otherCarrier")
            ShippingCarrier otherCarrier,

            Pageable pageable);


    // ==========================================
    // 20. SEARCH AND FILTER SHIPMENTS
    // ==========================================

    @Query("""
        SELECT s
        FROM Shipment s
        JOIN s.order o
        WHERE (
            :shipmentStatus IS NULL
            OR s.shipmentStatus = :shipmentStatus
        )
        AND (
            :shippingCarrier IS NULL
            OR s.shippingCarrier = :shippingCarrier
        )
        AND (
            :keyword IS NULL
            OR LOWER(s.shipmentNumber)
                LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(s.trackingNumber)
                LIKE LOWER(CONCAT('%', :keyword, '%'))
            OR LOWER(o.orderNumber)
                LIKE LOWER(CONCAT('%', :keyword, '%'))
        )
        """)
    Page<Shipment> searchShipments(

            @Param("shipmentStatus")
            ShipmentStatus shipmentStatus,

            @Param("shippingCarrier")
            ShippingCarrier shippingCarrier,

            @Param("keyword")
            String keyword,

            Pageable pageable);


    // ==========================================
    // 21. COUNT SHIPMENTS BY STATUS
    // ==========================================

    long countByShipmentStatus(

            ShipmentStatus shipmentStatus);


    // ==========================================
    // 22. COUNT SHIPMENTS BY CARRIER
    // ==========================================

    long countByShippingCarrier(

            ShippingCarrier shippingCarrier);


    // ==========================================
    // 23. COUNT CUSTOMER SHIPMENTS
    // ==========================================

    long countByOrderCustomerId(

            Long customerId);


    // ==========================================
    // 24. COUNT CUSTOMER SHIPMENTS BY STATUS
    // ==========================================

    long countByOrderCustomerIdAndShipmentStatus(

            Long customerId,

            ShipmentStatus shipmentStatus);


    // ==========================================
    // 25. COUNT DELAYED SHIPMENTS
    // ==========================================

    @Query("""
        SELECT COUNT(s)
        FROM Shipment s
        WHERE s.estimatedDeliveryDate < :currentDate
          AND s.shipmentStatus NOT IN :excludedStatuses
        """)
    long countDelayedShipments(

            @Param("currentDate")
            LocalDate currentDate,

            @Param("excludedStatuses")
            java.util.Collection<ShipmentStatus> excludedStatuses);


    // ==========================================
    // 26. FIND SHIPMENT WITH DATABASE LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s
        FROM Shipment s
        WHERE s.id = :shipmentId
        """)
    Optional<Shipment> findByIdForUpdate(

            @Param("shipmentId")
            Long shipmentId);


    // ==========================================
    // 27. FIND SHIPMENT BY ORDER WITH LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s
        FROM Shipment s
        WHERE s.order.id = :orderId
        """)
    Optional<Shipment> findByOrderIdForUpdate(

            @Param("orderId")
            Long orderId);


    // ==========================================
    // 28. FIND SHIPMENT BY NUMBER WITH LOCK
    // ==========================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT s
        FROM Shipment s
        WHERE s.shipmentNumber = :shipmentNumber
        """)
    Optional<Shipment> findByShipmentNumberForUpdate(

            @Param("shipmentNumber")
            String shipmentNumber);


    // ==========================================
    // 29. FIND ASSOCIATED ORDER ID
    // ==========================================

    @Query("""
        SELECT s.order.id
        FROM Shipment s
        WHERE s.id = :shipmentId
        """)
    Optional<Long> findOrderIdByShipmentId(

            @Param("shipmentId")
            Long shipmentId);

}