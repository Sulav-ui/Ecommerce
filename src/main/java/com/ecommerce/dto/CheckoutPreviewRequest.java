package com.ecommerce.dto;

import com.ecommerce.enums.PaymentMethod;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CheckoutPreviewRequest {

    @Positive(message = "Address ID must be positive")
    private Long addressId;

    private PaymentMethod paymentMethod;

    @Size(
        min = 3,
        max = 50,
        message = "Coupon code must contain 3 to 50 characters"
    )
    @Pattern(
        regexp = "^[a-zA-Z0-9_-]+$",
        message = "Coupon code contains invalid characters"
    )
    private String couponCode;
}