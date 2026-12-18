package com.ecommerce.dto;

import java.time.LocalDate;

import com.ecommerce.enums.ShippingCarrier;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
public class UpdateShipmentRequest {

    // ==========================================
    // 1. SHIPPING CARRIER
    // ==========================================

    private ShippingCarrier shippingCarrier;


    // ==========================================
    // 2. CUSTOM CARRIER NAME
    // ==========================================

    @Size(
        max = 100,
        message = "Carrier name cannot exceed 100 characters"
    )
    private String carrierName;


    // ==========================================
    // 3. TRACKING NUMBER
    // ==========================================

    @Size(
        min = 1,
        max = 100,
        message = "Tracking number must contain 1 to 100 characters"
    )
    @Pattern(
        regexp = "^[a-zA-Z0-9_-]+$",
        message = "Tracking number contains invalid characters"
    )
    private String trackingNumber;


    // ==========================================
    // 4. TRACKING URL
    // ==========================================

    @Size(
        max = 1000,
        message = "Tracking URL cannot exceed 1000 characters"
    )
    @Pattern(
        regexp = "^https://[^\\s]+$",
        message = "Tracking URL must use HTTPS"
    )
    private String trackingUrl;


    // ==========================================
    // 5. ESTIMATED DELIVERY DATE
    // ==========================================

    @FutureOrPresent(
        message = "Estimated delivery date cannot be in the past"
    )
    private LocalDate estimatedDeliveryDate;


    // ==========================================
    // 6. CURRENT LOCATION
    // ==========================================

    @Size(
        max = 255,
        message = "Current location cannot exceed 255 characters"
    )
    private String currentLocation;


    // ==========================================
    // 7. SHIPMENT NOTES
    // ==========================================

    @Size(
        max = 1000,
        message = "Shipment notes cannot exceed 1000 characters"
    )
    private String shipmentNotes;


    // ==========================================
    // 8. OPTIMISTIC LOCKING VERSION
    // ==========================================

    @NotNull(message = "Shipment version is required")
    @PositiveOrZero(
        message = "Shipment version cannot be negative"
    )
    private Long version;
}