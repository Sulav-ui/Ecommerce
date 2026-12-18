package com.ecommerce.dto;

import java.time.LocalDate;

import com.ecommerce.enums.ShipmentStatus;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UpdateShipmentStatusRequest {

    // ==========================================
    // 1. REQUESTED SHIPMENT STATUS
    // ==========================================

    @NotNull(message = "Shipment status is required")
    private ShipmentStatus shipmentStatus;


    // ==========================================
    // 2. CURRENT SHIPMENT LOCATION
    // ==========================================

    @Size(
        max = 255,
        message = "Location cannot exceed 255 characters"
    )
    private String location;


    // ==========================================
    // 3. TRACKING EVENT DESCRIPTION
    // ==========================================

    @Size(
        max = 1000,
        message = "Description cannot exceed 1000 characters"
    )
    private String description;


    // ==========================================
    // 4. DELIVERY FAILURE REASON
    // ==========================================

    @Size(
        max = 500,
        message = "Failure reason cannot exceed 500 characters"
    )
    private String failureReason;


    // ==========================================
    // 5. DELIVERY RECIPIENT
    // ==========================================

    @Size(
        max = 150,
        message = "Recipient name cannot exceed 150 characters"
    )
    private String receivedBy;


    // ==========================================
    // 6. UPDATED ESTIMATED DELIVERY DATE
    // ==========================================

    @FutureOrPresent(
        message = "Estimated delivery date cannot be in the past"
    )
    private LocalDate estimatedDeliveryDate;


    // ==========================================
    // 7. CUSTOMER VISIBILITY
    // ==========================================

    private boolean customerVisible = true;


    // ==========================================
    // 8. OPTIMISTIC LOCKING VERSION
    // ==========================================

    @NotNull(message = "Shipment version is required")
    @PositiveOrZero(
        message = "Shipment version cannot be negative"
    )
    private Long version;
}