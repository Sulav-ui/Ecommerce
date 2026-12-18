package com.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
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
public class CancelShipmentRequest {

    // ==========================================
    // 1. CANCELLATION REASON
    // ==========================================

    @NotBlank(
        message = "Cancellation reason is required"
    )
    @Size(
        min = 3,
        max = 500,
        message = "Cancellation reason must contain 3 to 500 characters"
    )
    private String cancellationReason;


    // ==========================================
    // 2. ADDITIONAL DESCRIPTION
    // ==========================================

    @Size(
        max = 1000,
        message = "Description cannot exceed 1000 characters"
    )
    private String description;


    // ==========================================
    // 3. OPTIMISTIC LOCKING VERSION
    // ==========================================

    @NotNull(message = "Shipment version is required")
    @PositiveOrZero(
        message = "Shipment version cannot be negative"
    )
    private Long version;
}