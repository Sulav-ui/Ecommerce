package com.ecommerce.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.ShipmentStatus;
import com.ecommerce.enums.ShippingCarrier;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShipmentTrackingResponse {

    // ==========================================
    // 1. SHIPMENT IDENTIFICATION
    // ==========================================

    private Long shipmentId;

    private String shipmentNumber;


    // ==========================================
    // 2. ORDER INFORMATION
    // ==========================================

    private Long orderId;

    private String orderNumber;

    private OrderStatus orderStatus;


    // ==========================================
    // 3. SHIPPING CARRIER
    // ==========================================

    private ShippingCarrier shippingCarrier;

    private String carrierDisplayName;


    // ==========================================
    // 4. TRACKING INFORMATION
    // ==========================================

    private String trackingNumber;

    private String trackingUrl;

    private String currentLocation;


    // ==========================================
    // 5. CURRENT SHIPMENT STATUS
    // ==========================================

    private ShipmentStatus shipmentStatus;

    private String statusMessage;


    // ==========================================
    // 6. SHIPPING ADDRESS
    // ==========================================

    private OrderAddressResponse shippingAddress;


    // ==========================================
    // 7. DELIVERY INFORMATION
    // ==========================================

    private LocalDate estimatedDeliveryDate;

    private int deliveryAttempts;

    private String deliveryFailureReason;

    private String receivedBy;


    // ==========================================
    // 8. DELIVERY TIMESTAMPS
    // ==========================================

    private LocalDateTime packedAt;

    private LocalDateTime shippedAt;

    private LocalDateTime inTransitAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;

    private LocalDateTime deliveryFailedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime lastTrackingUpdateAt;


    // ==========================================
    // 9. DELIVERY PROGRESS
    // ==========================================

    private int currentStage;

    private int totalStages = 6;

    private int progressPercentage;


    // ==========================================
    // 10. TRACKING HISTORY
    // ==========================================

    private ShipmentTrackingHistoryResponse latestEvent;

    private List<ShipmentTrackingHistoryResponse> trackingHistory =
            new ArrayList<>();

    private long totalTrackingEvents;


    // ==========================================
    // 11. SHIPMENT FLAGS
    // ==========================================

    private boolean trackingInformationAvailable;

    private boolean dispatched;

    private boolean delivered;

    private boolean deliveryDelayed;

    private boolean deliveryFailed;

    private boolean cancelled;

    private boolean terminal;


    // ==========================================
    // 12. RESPONSE TIMESTAMP
    // ==========================================

    private LocalDateTime retrievedAt;


    // ==========================================
    // 13. CHECK TRACKING HISTORY AVAILABILITY
    // ==========================================

    public boolean hasTrackingHistory() {

        return trackingHistory != null

                && !trackingHistory.isEmpty();
    }


    // ==========================================
    // 14. CHECK ESTIMATED DELIVERY AVAILABILITY
    // ==========================================

    public boolean hasEstimatedDeliveryDate() {

        return estimatedDeliveryDate != null;
    }


    // ==========================================
    // 15. CHECK EXTERNAL TRACKING AVAILABILITY
    // ==========================================

    public boolean hasTrackingUrl() {

        return trackingUrl != null

                && !trackingUrl.isBlank();
    }


    // ==========================================
    // 16. CHECK SHIPMENT COMPLETION
    // ==========================================

    public boolean isCompleted() {

        return shipmentStatus ==
                ShipmentStatus.DELIVERED;
    }
}