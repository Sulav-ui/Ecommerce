package com.ecommerce.dto;

import java.time.LocalDate;

import com.ecommerce.enums.ShippingCarrier;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateShipmentRequest {

    // ==========================================
    // 1. ORDER ID
    // ==========================================

    @NotNull(message = "Order ID is required")
    @Positive(message = "Order ID must be positive")
    private Long orderId;


    // ==========================================
    // 2. SHIPPING CARRIER
    // ==========================================

    private ShippingCarrier shippingCarrier;


    // ==========================================
    // 3. CUSTOM CARRIER NAME
    // ==========================================

    @Size(
        max = 100,
        message = "Carrier name cannot exceed 100 characters"
    )
    private String carrierName;


    // ==========================================
    // 4. TRACKING NUMBER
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
    // 5. TRACKING URL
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
    // 6. ESTIMATED DELIVERY DATE
    // ==========================================

    @FutureOrPresent(
        message = "Estimated delivery date cannot be in the past"
    )
    private LocalDate estimatedDeliveryDate;


    // ==========================================
    // 7. CURRENT LOCATION
    // ==========================================

    @Size(
        max = 255,
        message = "Current location cannot exceed 255 characters"
    )
    private String currentLocation;


    // ==========================================
    // 8. SHIPMENT NOTES
    // ==========================================

    @Size(
        max = 1000,
        message = "Shipment notes cannot exceed 1000 characters"
    )
    private String shipmentNotes;
}