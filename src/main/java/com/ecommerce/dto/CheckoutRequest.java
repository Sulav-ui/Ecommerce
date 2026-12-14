package com.ecommerce.dto;

import com.ecommerce.enums.PaymentMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CheckoutRequest {

    @NotNull(message = "Shipping address is required")
    @Positive(message = "Address ID must be positive")
    private Long addressId;


    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;


    @NotBlank(message = "Idempotency key is required")
    @Size(
        min = 16,
        max = 100,
        message = "Idempotency key must be between 16 and 100 characters"
    )
    private String idempotencyKey;


    @Size(
        min = 3,
        max = 50,
        message = "Coupon code must be between 3 and 50 characters"
    )
    @Pattern(
        regexp = "^[a-zA-Z0-9_-]+$",
        message = "Invalid coupon code format"
    )
    private String couponCode;

}