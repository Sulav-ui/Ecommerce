package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.ShipmentStatus;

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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "shipment_tracking_history",

    indexes = {

        @Index(
            name = "idx_tracking_history_shipment",
            columnList = "shipment_id"
        ),

        @Index(
            name = "idx_tracking_history_status",
            columnList = "shipment_status"
        ),

        @Index(
            name = "idx_tracking_history_event_time",
            columnList = "event_time"
        ),

        @Index(
            name = "idx_tracking_history_shipment_time",
            columnList = "shipment_id, event_time"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentTrackingHistory {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. SHIPMENT RELATIONSHIP
    // ==========================================

    @ManyToOne(
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "shipment_id",
        nullable = false,
        updatable = false
    )
    private Shipment shipment;


    // ==========================================
    // 3. PREVIOUS SHIPMENT STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "previous_status",
        length = 30,
        updatable = false
    )
    private ShipmentStatus previousStatus;


    // ==========================================
    // 4. CURRENT STATUS AT EVENT TIME
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "shipment_status",
        nullable = false,
        updatable = false,
        length = 30
    )
    private ShipmentStatus shipmentStatus;


    // ==========================================
    // 5. EVENT LOCATION
    // ==========================================

    @Column(
        name = "location",
        length = 255,
        updatable = false
    )
    private String location;


    // ==========================================
    // 6. EVENT DESCRIPTION
    // ==========================================

    @Column(
        name = "description",
        nullable = false,
        updatable = false,
        length = 1000
    )
    private String description;


    // ==========================================
    // 7. DELIVERY ATTEMPT SNAPSHOT
    // ==========================================

    @Column(
        name = "delivery_attempt",
        nullable = false,
        updatable = false
    )
    private int deliveryAttempt = 0;


    // ==========================================
    // 8. DELIVERY FAILURE REASON
    // ==========================================

    @Column(
        name = "failure_reason",
        length = 500,
        updatable = false
    )
    private String failureReason;


    // ==========================================
    // 9. CANCELLATION REASON
    // ==========================================

    @Column(
        name = "cancellation_reason",
        length = 500,
        updatable = false
    )
    private String cancellationReason;


    // ==========================================
    // 10. DELIVERY RECIPIENT
    // ==========================================

    @Column(
        name = "received_by",
        length = 150,
        updatable = false
    )
    private String receivedBy;


    // ==========================================
    // 11. CUSTOMER VISIBILITY
    // ==========================================

    @Column(
        name = "customer_visible",
        nullable = false,
        updatable = false
    )
    private boolean customerVisible = true;


    // ==========================================
    // 12. OPERATIONAL AUDIT INFORMATION
    // ==========================================

    @Column(
        name = "updated_by",
        nullable = false,
        updatable = false,
        length = 255
    )
    private String updatedBy;


    // ==========================================
    // 13. EVENT TIMESTAMP
    // ==========================================

    @Column(
        name = "event_time",
        nullable = false,
        updatable = false
    )
    private LocalDateTime eventTime;


    // ==========================================
    // 14. RECORD CREATION TIMESTAMP
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;


    // ==========================================
    // 15. ENTITY LIFECYCLE CALLBACK
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        if (createdAt == null) {

            createdAt = now;
        }

        if (eventTime == null) {

            eventTime = now;
        }

        if (shipment == null) {

            throw new IllegalStateException(
                    "Shipment is required");
        }

        if (shipmentStatus == null) {

            throw new IllegalStateException(
                    "Shipment status is required");
        }

        if (description == null
                || description.isBlank()) {

            throw new IllegalStateException(
                    "Tracking event description is required");
        }

        if (updatedBy == null
                || updatedBy.isBlank()) {

            throw new IllegalStateException(
                    "Tracking event actor is required");
        }

        if (deliveryAttempt < 0) {

            throw new IllegalStateException(
                    "Delivery attempt cannot be negative");
        }

        if (shipmentStatus == ShipmentStatus.DELIVERY_FAILED

                && (failureReason == null
                    || failureReason.isBlank())) {

            throw new IllegalStateException(
                    "Delivery failure reason is required");
        }

        if (shipmentStatus == ShipmentStatus.CANCELLED

                && (cancellationReason == null
                    || cancellationReason.isBlank())) {

            throw new IllegalStateException(
                    "Shipment cancellation reason is required");
        }
    }


    // ==========================================
    // 16. CHECK INITIAL SHIPMENT EVENT
    // ==========================================

    public boolean isInitialEvent() {

        return previousStatus == null

                && shipmentStatus == ShipmentStatus.PENDING;
    }


    // ==========================================
    // 17. CHECK STATUS CHANGE
    // ==========================================

    public boolean isStatusChanged() {

        return previousStatus != null

                && shipmentStatus != null

                && previousStatus != shipmentStatus;
    }


    // ==========================================
    // 18. CHECK LOCATION UPDATE
    // ==========================================

    public boolean isLocationUpdate() {

        return previousStatus != null

                && previousStatus == shipmentStatus

                && location != null

                && !location.isBlank();
    }


    // ==========================================
    // 19. CHECK PACKING EVENT
    // ==========================================

    public boolean isPackingEvent() {

        return isStatusChanged()

                && shipmentStatus == ShipmentStatus.PACKED;
    }


    // ==========================================
    // 20. CHECK DISPATCH EVENT
    // ==========================================

    public boolean isDispatchEvent() {

        return isStatusChanged()

                && shipmentStatus == ShipmentStatus.SHIPPED;
    }


    // ==========================================
    // 21. CHECK TRANSIT EVENT
    // ==========================================

    public boolean isTransitEvent() {

        return isStatusChanged()

                && shipmentStatus == ShipmentStatus.IN_TRANSIT;
    }


    // ==========================================
    // 22. CHECK OUT FOR DELIVERY EVENT
    // ==========================================

    public boolean isOutForDeliveryEvent() {

        return isStatusChanged()

                && shipmentStatus ==
                    ShipmentStatus.OUT_FOR_DELIVERY;
    }


    // ==========================================
    // 23. CHECK SUCCESSFUL DELIVERY EVENT
    // ==========================================

    public boolean isDeliveryEvent() {

        return isStatusChanged()

                && shipmentStatus == ShipmentStatus.DELIVERED;
    }


    // ==========================================
    // 24. CHECK FAILED DELIVERY EVENT
    // ==========================================

    public boolean isDeliveryFailureEvent() {

        return isStatusChanged()

                && shipmentStatus ==
                    ShipmentStatus.DELIVERY_FAILED;
    }


    // ==========================================
    // 25. CHECK CANCELLATION EVENT
    // ==========================================

    public boolean isCancellationEvent() {

        return isStatusChanged()

                && shipmentStatus == ShipmentStatus.CANCELLED;
    }


    // ==========================================
    // 26. CHECK REACTIVATION EVENT
    // ==========================================

    public boolean isReactivationEvent() {

        return previousStatus == ShipmentStatus.CANCELLED

                && shipmentStatus == ShipmentStatus.PENDING;
    }


    // ==========================================
    // 27. CHECK DELIVERY RETRY EVENT
    // ==========================================

    public boolean isDeliveryRetryEvent() {

        return previousStatus ==
                    ShipmentStatus.DELIVERY_FAILED

                && shipmentStatus ==
                    ShipmentStatus.OUT_FOR_DELIVERY;
    }
}