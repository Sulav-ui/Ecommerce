package com.ecommerce.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.ecommerce.entity.StockReservation;
import com.ecommerce.enums.ReservationStatus;

import jakarta.persistence.LockModeType;

@Repository
public interface StockReservationRepository
        extends JpaRepository<StockReservation, Long> {

    // 1. Retrieve reservation associated with an order item
    Optional<StockReservation> findByOrderItemId(
            Long orderItemId);

    // 2. Check whether an order item has a reservation
    boolean existsByOrderItemId(
            Long orderItemId);

    // 3. Retrieve all reservations associated with an order
    List<StockReservation> findByOrderItemOrderIdOrderByIdAsc(
            Long orderId);

    // 4. Retrieve order reservations by status
    List<StockReservation>
            findByOrderItemOrderIdAndReservationStatus(
                    Long orderId,
                    ReservationStatus reservationStatus);

    // 5. Retrieve expired reservation candidates
    List<StockReservation>
            findByReservationStatusAndExpiresAtLessThanEqual(
                    ReservationStatus reservationStatus,
                    LocalDateTime expiresAt,
                    Pageable pageable);

    // 6. Count reservations by status
    long countByReservationStatus(
            ReservationStatus reservationStatus);

    // 7. Lock an individual reservation
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT sr FROM StockReservation sr
            WHERE sr.id = :reservationId
            """)
    Optional<StockReservation> findByIdForUpdate(
            @Param("reservationId") Long reservationId);

    // 8. Lock all reservations belonging to an order
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT sr FROM StockReservation sr
            WHERE sr.orderItem.order.id = :orderId
            ORDER BY sr.orderItem.product.id ASC
            """)
    List<StockReservation> findByOrderIdForUpdate(
            @Param("orderId") Long orderId);
    
    @Query("""
            SELECT DISTINCT sr.orderItem.order.id
            FROM StockReservation sr
            WHERE sr.reservationStatus = :status
            AND sr.expiresAt <= :currentTime
            ORDER BY sr.orderItem.order.id ASC
            """)
    List<Long> findExpiredOrderIds(
            @Param("status") ReservationStatus status,
            @Param("currentTime") LocalDateTime currentTime,
            Pageable pageable);
}