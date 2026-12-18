package com.ecommerce.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "shipments",

    uniqueConstraints = {

        @UniqueConstraint(
            name = "uk_shipment_order",
            columnNames = "order_id"
        ),

        @UniqueConstraint(
            name = "uk_shipment_number",
            columnNames = "shipment_number"
        ),

        @UniqueConstraint(
            name = "uk_shipment_carrier_tracking",
            columnNames = {
                "shipping_carrier",
                "tracking_number"
            }
        )
    },

    indexes = {

        @Index(
            name = "idx_shipment_status",
            columnList = "shipment_status"
        ),

        @Index(
            name = "idx_shipment_carrier",
            columnList = "shipping_carrier"
        ),

        @Index(
            name = "idx_shipment_created_at",
            columnList = "created_at"
        ),

        @Index(
            name = "idx_shipment_estimated_delivery",
            columnList = "estimated_delivery_date"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Shipment {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. ORDER RELATIONSHIP
    // ==========================================

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "order_id",
        nullable = false,
        updatable = false
    )
    private Order order;


    // ==========================================
    // 3. SHIPMENT IDENTIFICATION
    // ==========================================

    @Column(
        name = "shipment_number",
        nullable = false,
        updatable = false,
        length = 50
    )
    private String shipmentNumber;


    // ==========================================
    // 4. SHIPPING CARRIER
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "shipping_carrier",
        length = 30
    )
    private ShippingCarrier shippingCarrier;


    @Column(
        name = "carrier_name",
        length = 100
    )
    private String carrierName;


    // ==========================================
    // 5. TRACKING INFORMATION
    // ==========================================

    @Column(
        name = "tracking_number",
        length = 100
    )
    private String trackingNumber;


    @Column(
        name = "tracking_url",
        length = 1000
    )
    private String trackingUrl;


    // ==========================================
    // 6. SHIPMENT STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "shipment_status",
        nullable = false,
        length = 30
    )
    private ShipmentStatus shipmentStatus =
            ShipmentStatus.PENDING;


    // ==========================================
    // 7. DELIVERY INFORMATION
    // ==========================================

    @Column(name = "estimated_delivery_date")
    private LocalDate estimatedDeliveryDate;


    @Column(
        name = "current_location",
        length = 255
    )
    private String currentLocation;


    @Column(
        name = "delivery_attempts",
        nullable = false
    )
    private int deliveryAttempts = 0;


    @Column(
        name = "delivery_failure_reason",
        length = 500
    )
    private String deliveryFailureReason;


    @Column(
        name = "received_by",
        length = 150
    )
    private String receivedBy;


    // ==========================================
    // 8. SHIPMENT NOTES
    // ==========================================

    @Column(
        name = "shipment_notes",
        length = 1000
    )
    private String shipmentNotes;


    @Column(
        name = "cancellation_reason",
        length = 500
    )
    private String cancellationReason;


    // ==========================================
    // 9. SHIPMENT LIFECYCLE TIMESTAMPS
    // ==========================================

    @Column(name = "packed_at")
    private LocalDateTime packedAt;


    @Column(name = "shipped_at")
    private LocalDateTime shippedAt;


    @Column(name = "in_transit_at")
    private LocalDateTime inTransitAt;


    @Column(name = "out_for_delivery_at")
    private LocalDateTime outForDeliveryAt;


    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;


    @Column(name = "delivery_failed_at")
    private LocalDateTime deliveryFailedAt;


    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;


    @Column(name = "reactivated_at")
    private LocalDateTime reactivatedAt;


    @Column(name = "last_tracking_update_at")
    private LocalDateTime lastTrackingUpdateAt;


    // ==========================================
    // 10. OPERATIONAL AUDIT INFORMATION
    // ==========================================

    @Column(
        name = "created_by",
        nullable = false,
        updatable = false,
        length = 255
    )
    private String createdBy;


    @Column(
        name = "updated_by",
        nullable = false,
        length = 255
    )
    private String updatedBy;


    // ==========================================
    // 11. AUDIT TIMESTAMPS
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;


    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;


    // ==========================================
    // 12. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    @Column(
        name = "version",
        nullable = false
    )
    private Long version;


    // ==========================================
    // 13. ENTITY LIFECYCLE CALLBACKS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        if (createdAt == null) {

            createdAt = now;
        }

        updatedAt = now;

        if (shipmentStatus == null) {

            shipmentStatus = ShipmentStatus.PENDING;
        }

        if (lastTrackingUpdateAt == null) {

            lastTrackingUpdateAt = now;
        }

        if (updatedBy == null) {

            updatedBy = createdBy;
        }
    }


    @PreUpdate
    public void onUpdate() {

        updatedAt = LocalDateTime.now();
    }


    // ==========================================
    // 14. CHECK TRACKING INFORMATION
    // ==========================================

    public boolean hasTrackingInformation() {

        return shippingCarrier != null

                && trackingNumber != null

                && !trackingNumber.isBlank()

                && (shippingCarrier != ShippingCarrier.OTHER

                    || (carrierName != null
                        && !carrierName.isBlank()));
    }


    // ==========================================
    // 15. GET CARRIER DISPLAY NAME
    // ==========================================

    public String getCarrierDisplayName() {

        if (shippingCarrier == null) {

            return null;
        }

        if (shippingCarrier == ShippingCarrier.OTHER

                && carrierName != null

                && !carrierName.isBlank()) {

            return carrierName;
        }

        return shippingCarrier.getDisplayName();
    }


    // ==========================================
    // 16. CHECK PENDING STATUS
    // ==========================================

    public boolean isPending() {

        return shipmentStatus == ShipmentStatus.PENDING;
    }


    // ==========================================
    // 17. CHECK PACKED STATUS
    // ==========================================

    public boolean isPacked() {

        return shipmentStatus == ShipmentStatus.PACKED;
    }


    // ==========================================
    // 18. CHECK DISPATCH STATUS
    // ==========================================

    public boolean isDispatched() {

        if (shipmentStatus == null) {

            return false;
        }

        return switch (shipmentStatus) {

            case SHIPPED,
                 IN_TRANSIT,
                 OUT_FOR_DELIVERY,
                 DELIVERED,
                 DELIVERY_FAILED -> true;

            default -> false;
        };
    }


    // ==========================================
    // 19. CHECK DELIVERED STATUS
    // ==========================================

    public boolean isDelivered() {

        return shipmentStatus == ShipmentStatus.DELIVERED;
    }


    // ==========================================
    // 20. CHECK CANCELLED STATUS
    // ==========================================

    public boolean isCancelled() {

        return shipmentStatus == ShipmentStatus.CANCELLED;
    }


    // ==========================================
    // 21. CHECK DELIVERY FAILURE
    // ==========================================

    public boolean isDeliveryFailed() {

        return shipmentStatus ==
                ShipmentStatus.DELIVERY_FAILED;
    }


    // ==========================================
    // 22. CHECK TERMINAL STATUS
    // ==========================================

    public boolean isTerminal() {

        return isDelivered() || isCancelled();
    }


    // ==========================================
    // 23. CHECK SHIPMENT CANCELLATION
    // ==========================================

    public boolean isCancellationAllowed() {

        return shipmentStatus == ShipmentStatus.PENDING

                || shipmentStatus == ShipmentStatus.PACKED;
    }


    // ==========================================
    // 24. CHECK SHIPMENT REACTIVATION
    // ==========================================

    public boolean isReactivationAllowed() {

        return isCancelled() && shippedAt == null;
    }


    // ==========================================
    // 25. CHECK TRACKING UPDATE ELIGIBILITY
    // ==========================================

    public boolean isTrackingUpdateAllowed() {

        return isPending() || isPacked();
    }


    // ==========================================
    // 26. CHECK DELIVERY DELAY
    // ==========================================

    public boolean isDeliveryDelayed() {

        return estimatedDeliveryDate != null

                && !isTerminal()

                && LocalDate.now()
                    .isAfter(estimatedDeliveryDate);
    }


    // ==========================================
    // 27. CHECK DISPATCH ELIGIBILITY
    // ==========================================

    public boolean isReadyForDispatch() {

        return isPacked()

                && hasTrackingInformation();
    }
}