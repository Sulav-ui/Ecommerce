package com.ecommerce.dto;

import com.ecommerce.enums.CancellationReason;

import jakarta.validation.constraints.NotBlank;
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
public class AdminCancellationRequest {


    // ==========================================
    // 1. ORDER ID
    // ==========================================

    @NotNull(message = "Order ID is required")
    @Positive(message = "Order ID must be positive")
    private Long orderId;


    // ==========================================
    // 2. CANCELLATION REASON
    // ==========================================

    @NotNull(message = "Cancellation reason is required")
    private CancellationReason cancellationReason;


    // ==========================================
    // 3. ADMINISTRATOR REASON DESCRIPTION
    // ==========================================

    @NotBlank(message = "Cancellation description is required")
    @Size(
            min = 3,
            max = 1000,
            message = "Cancellation description must contain 3 to 1000 characters"
    )
    private String reasonDescription;


    // ==========================================
    // 4. IDEMPOTENCY KEY
    // ==========================================

    @NotBlank(message = "Idempotency key is required")
    @Size(
            min = 16,
            max = 100,
            message = "Idempotency key must contain 16 to 100 characters"
    )
    @Pattern(
            regexp = "^[a-zA-Z0-9_-]+$",
            message = "Idempotency key contains invalid characters"
    )
    private String idempotencyKey;

}