package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.ReservationStatus;

import jakarta.persistence.*;
import jakarta.persistence.Index;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "stock_reservations",
        indexes = {
                @Index(
                        name = "idx_reservation_status_expiry",
                        columnList =
                                "reservation_status, expires_at")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class StockReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Order item relationship
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id",
            nullable = false,
            unique = true,
            updatable = false)
    private OrderItem orderItem;

    // Reserved quantity
    @Column(nullable = false, updatable = false)
    private int quantity;

    // Reservation status
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReservationStatus reservationStatus =
            ReservationStatus.RESERVED;

    // Reservation expiration
    @Column(nullable = false, updatable = false)
    private LocalDateTime expiresAt;

    // Confirmation timestamp
    private LocalDateTime confirmedAt;

    // Release timestamp
    private LocalDateTime releasedAt;

    // Reason for releasing inventory
    @Column(length = 500)
    private String releaseReason;

    // Audit timestamps
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }
}