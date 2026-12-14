package com.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CouponValidationRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(
        min = 3,
        max = 50,
        message = "Coupon code must be between 3 and 50 characters"
    )
    @Pattern(
        regexp = "^[a-zA-Z0-9_-]+$",
        message = "Coupon code contains invalid characters"
    )
    private String couponCode;

}