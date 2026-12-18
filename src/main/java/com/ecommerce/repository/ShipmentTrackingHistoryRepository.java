package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ecommerce.entity.ShipmentTrackingHistory;
import com.ecommerce.enums.ShipmentStatus;

@org.springframework.stereotype.Repository
public interface ShipmentTrackingHistoryRepository
        extends Repository<ShipmentTrackingHistory, Long> {

    // ==========================================
    // 1. SAVE TRACKING HISTORY
    // ==========================================

    <S extends ShipmentTrackingHistory> S save(S history);


    // ==========================================
    // 2. FIND TRACKING HISTORY BY ID
    // ==========================================

    Optional<ShipmentTrackingHistory> findById(
            Long historyId);


    // ==========================================
    // 3. FIND HISTORY BY ID AND SHIPMENT
    // ==========================================

    Optional<ShipmentTrackingHistory> findByIdAndShipmentId(

            Long historyId,

            Long shipmentId);


    // ==========================================
    // 4. FIND COMPLETE SHIPMENT HISTORY
    // NEWEST EVENT FIRST
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentIdOrderByEventTimeDescIdDesc(

                    Long shipmentId);


    // ==========================================
    // 5. FIND COMPLETE SHIPMENT HISTORY
    // OLDEST EVENT FIRST
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentIdOrderByEventTimeAscIdAsc(

                    Long shipmentId);


    // ==========================================
    // 6. FIND PAGINATED SHIPMENT HISTORY
    // ==========================================

    Page<ShipmentTrackingHistory> findByShipmentId(

            Long shipmentId,

            Pageable pageable);


    // ==========================================
    // 7. FIND CUSTOMER-VISIBLE SHIPMENT HISTORY
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(

                    Long shipmentId);


    // ==========================================
    // 8. FIND CUSTOMER-OWNED VISIBLE HISTORY
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(

                    Long shipmentId,

                    Long customerId);


    // ==========================================
    // 9. FIND PAGINATED CUSTOMER HISTORY
    // ==========================================

    Page<ShipmentTrackingHistory>
            findByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrue(

                    Long shipmentId,

                    Long customerId,

                    Pageable pageable);


    // ==========================================
    // 10. FIND HISTORY BY SHIPMENT STATUS
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentIdAndShipmentStatusOrderByEventTimeDescIdDesc(

                    Long shipmentId,

                    ShipmentStatus shipmentStatus);


    // ==========================================
    // 11. FIND LATEST TRACKING EVENT
    // ==========================================

    Optional<ShipmentTrackingHistory>
            findFirstByShipmentIdOrderByEventTimeDescIdDesc(

                    Long shipmentId);


    // ==========================================
    // 12. FIND LATEST CUSTOMER-VISIBLE EVENT
    // ==========================================

    Optional<ShipmentTrackingHistory>
            findFirstByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(

                    Long shipmentId,

                    Long customerId);


    // ==========================================
    // 13. FIND FIRST TRACKING EVENT
    // ==========================================

    Optional<ShipmentTrackingHistory>
            findFirstByShipmentIdOrderByEventTimeAscIdAsc(

                    Long shipmentId);


    // ==========================================
    // 14. FIND LATEST EVENT BY STATUS
    // ==========================================

    Optional<ShipmentTrackingHistory>
            findFirstByShipmentIdAndShipmentStatusOrderByEventTimeDescIdDesc(

                    Long shipmentId,

                    ShipmentStatus shipmentStatus);


    // ==========================================
    // 15. FIND HISTORY BY ORDER ID
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentOrderIdOrderByEventTimeDescIdDesc(

                    Long orderId);


    // ==========================================
    // 16. FIND CUSTOMER-VISIBLE HISTORY BY ORDER
    // ==========================================

    List<ShipmentTrackingHistory>
            findByShipmentOrderIdAndShipmentOrderCustomerIdAndCustomerVisibleTrueOrderByEventTimeDescIdDesc(

                    Long orderId,

                    Long customerId);


    // ==========================================
    // 17. FIND STATUS TRANSITION HISTORY
    // ==========================================

    @Query("""
        SELECT h
        FROM ShipmentTrackingHistory h
        WHERE h.shipment.id = :shipmentId
          AND (
                h.previousStatus IS NULL
                OR h.previousStatus <> h.shipmentStatus
          )
        ORDER BY h.eventTime DESC, h.id DESC
        """)
    List<ShipmentTrackingHistory> findStatusTransitionHistory(

            @Param("shipmentId")
            Long shipmentId);


    // ==========================================
    // 18. FIND DELIVERY FAILURE HISTORY
    // ==========================================

    @Query("""
        SELECT h
        FROM ShipmentTrackingHistory h
        WHERE h.shipment.id = :shipmentId
          AND h.shipmentStatus = :failureStatus
          AND h.previousStatus <> h.shipmentStatus
        ORDER BY h.eventTime DESC, h.id DESC
        """)
    List<ShipmentTrackingHistory> findDeliveryFailureHistory(

            @Param("shipmentId")
            Long shipmentId,

            @Param("failureStatus")
            ShipmentStatus failureStatus);


    // ==========================================
    // 19. FIND TRACKING EVENTS BY DATE RANGE
    // ==========================================

    @Query("""
        SELECT h
        FROM ShipmentTrackingHistory h
        WHERE h.shipment.id = :shipmentId
          AND h.eventTime >= :startDate
          AND h.eventTime < :endDate
        ORDER BY h.eventTime DESC, h.id DESC
        """)
    List<ShipmentTrackingHistory> findHistoryByDateRange(

            @Param("shipmentId")
            Long shipmentId,

            @Param("startDate")
            LocalDateTime startDate,

            @Param("endDate")
            LocalDateTime endDate);


    // ==========================================
    // 20. COUNT SHIPMENT HISTORY RECORDS
    // ==========================================

    long countByShipmentId(
            Long shipmentId);


    // ==========================================
    // 21. COUNT CUSTOMER-VISIBLE HISTORY
    // ==========================================

    long countByShipmentIdAndCustomerVisibleTrue(
            Long shipmentId);


    // ==========================================
    // 22. COUNT CUSTOMER-OWNED VISIBLE HISTORY
    // ==========================================

    long countByShipmentIdAndShipmentOrderCustomerIdAndCustomerVisibleTrue(

            Long shipmentId,

            Long customerId);


    // ==========================================
    // 23. COUNT HISTORY BY STATUS
    // ==========================================

    long countByShipmentIdAndShipmentStatus(

            Long shipmentId,

            ShipmentStatus shipmentStatus);


    // ==========================================
    // 24. CHECK WHETHER SHIPMENT HAS HISTORY
    // ==========================================

    boolean existsByShipmentId(
            Long shipmentId);


    // ==========================================
    // 25. CHECK INITIAL TRACKING EVENT
    // ==========================================

    boolean existsByShipmentIdAndPreviousStatusIsNullAndShipmentStatus(

            Long shipmentId,

            ShipmentStatus shipmentStatus);


    // ==========================================
    // 26. CHECK STATUS TRANSITION HISTORY
    // ==========================================

    boolean existsByShipmentIdAndPreviousStatusAndShipmentStatus(

            Long shipmentId,

            ShipmentStatus previousStatus,

            ShipmentStatus shipmentStatus);
}