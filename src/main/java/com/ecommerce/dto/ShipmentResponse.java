package com.ecommerce.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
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
public class ShipmentResponse {

    // ==========================================
    // 1. SHIPMENT IDENTIFICATION
    // ==========================================

    private Long id;

    private String shipmentNumber;


    // ==========================================
    // 2. ORDER INFORMATION
    // ==========================================

    private Long orderId;

    private String orderNumber;

    private OrderStatus orderStatus;

    private PaymentStatus paymentStatus;


    // ==========================================
    // 3. CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;

    private String customerFirstName;

    private String customerLastName;

    private String customerEmail;


    // ==========================================
    // 4. SHIPPING CARRIER
    // ==========================================

    private ShippingCarrier shippingCarrier;

    private String carrierName;

    private String carrierDisplayName;


    // ==========================================
    // 5. TRACKING INFORMATION
    // ==========================================

    private String trackingNumber;

    private String trackingUrl;

    private String currentLocation;


    // ==========================================
    // 6. SHIPMENT STATUS
    // ==========================================

    private ShipmentStatus shipmentStatus;


    // ==========================================
    // 7. SHIPPING ADDRESS
    // ==========================================

    private OrderAddressResponse shippingAddress;


    // ==========================================
    // 8. DELIVERY INFORMATION
    // ==========================================

    private LocalDate estimatedDeliveryDate;

    private int deliveryAttempts;

    private String deliveryFailureReason;

    private String receivedBy;


    // ==========================================
    // 9. OPERATIONAL NOTES
    // ==========================================

    private String shipmentNotes;

    private String cancellationReason;


    // ==========================================
    // 10. SHIPMENT LIFECYCLE TIMESTAMPS
    // ==========================================

    private LocalDateTime packedAt;

    private LocalDateTime shippedAt;

    private LocalDateTime inTransitAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;

    private LocalDateTime deliveryFailedAt;

    private LocalDateTime cancelledAt;

    private LocalDateTime reactivatedAt;

    private LocalDateTime lastTrackingUpdateAt;


    // ==========================================
    // 11. SHIPMENT ELIGIBILITY FLAGS
    // ==========================================

    private boolean trackingInformationAvailable;

    private boolean trackingUpdateAllowed;

    private boolean cancellationAllowed;

    private boolean reactivationAllowed;

    private boolean readyForDispatch;

    private boolean dispatched;

    private boolean delivered;

    private boolean deliveryDelayed;

    private boolean terminal;


    // ==========================================
    // 12. TRACKING HISTORY INFORMATION
    // ==========================================

    private long totalTrackingEvents;


    // ==========================================
    // 13. OPERATIONAL AUDIT INFORMATION
    // ==========================================

    private String createdBy;

    private String updatedBy;


    // ==========================================
    // 14. AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;


    // ==========================================
    // 15. OPTIMISTIC LOCKING VERSION
    // ==========================================

    private Long version;
}