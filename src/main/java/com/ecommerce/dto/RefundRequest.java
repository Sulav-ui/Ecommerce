package com.ecommerce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RefundRequest {

    @NotNull(message = "Refund amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Refund amount must be at least 0.01"
    )
    @Digits(
        integer = 17,
        fraction = 2,
        message = "Invalid refund amount format"
    )
    private BigDecimal amount;

    @NotBlank(message = "Refund reason is required")
    @Size(
        max = 500,
        message = "Refund reason cannot exceed 500 characters"
    )
    private String refundReason;

    @NotBlank(message = "Idempotency key is required")
    @Size(
        min = 16,
        max = 100,
        message = "Idempotency key must contain 16 to 100 characters"
    )
    private String idempotencyKey;

}