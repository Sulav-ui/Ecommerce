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
public class CancellationRetryRequest {


    // ==========================================
    // 1. RETRY REASON
    // ==========================================

    @NotBlank(message = "Retry reason is required")
    @Size(
            min = 3,
            max = 1000,
            message = "Retry reason must contain 3 to 1000 characters"
    )
    private String retryReason;


    // ==========================================
    // 2. OPTIMISTIC LOCKING VERSION
    // ==========================================

    @NotNull(message = "Cancellation version is required")
    @PositiveOrZero(
            message = "Cancellation version cannot be negative"
    )
    private Long version;

}