package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.ShipmentStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentTrackingHistoryResponse {

    // ==========================================
    // 1. TRACKING EVENT IDENTIFICATION
    // ==========================================

    private Long id;


    // ==========================================
    // 2. SHIPMENT INFORMATION
    // ==========================================

    private Long shipmentId;

    private String shipmentNumber;


    // ==========================================
    // 3. STATUS TRANSITION
    // ==========================================

    private ShipmentStatus previousStatus;

    private ShipmentStatus shipmentStatus;


    // ==========================================
    // 4. TRACKING EVENT DETAILS
    // ==========================================

    private String location;

    private String description;


    // ==========================================
    // 5. DELIVERY INFORMATION
    // ==========================================

    private int deliveryAttempt;

    private String failureReason;

    private String cancellationReason;

    private String receivedBy;


    // ==========================================
    // 6. CUSTOMER VISIBILITY
    // ==========================================

    private boolean customerVisible;


    // ==========================================
    // 7. TRACKING EVENT CLASSIFICATION
    // ==========================================

    private boolean initialEvent;

    private boolean statusChanged;

    private boolean locationUpdate;

    private boolean packingEvent;

    private boolean dispatchEvent;

    private boolean transitEvent;

    private boolean outForDeliveryEvent;

    private boolean deliveryEvent;

    private boolean deliveryFailureEvent;

    private boolean cancellationEvent;

    private boolean reactivationEvent;

    private boolean deliveryRetryEvent;


    // ==========================================
    // 8. OPERATIONAL AUDIT INFORMATION
    // ==========================================

    private String updatedBy;


    // ==========================================
    // 9. EVENT TIMESTAMPS
    // ==========================================

    private LocalDateTime eventTime;

    private LocalDateTime createdAt;
}