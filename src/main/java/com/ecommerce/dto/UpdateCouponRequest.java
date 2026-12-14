package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.DiscountType;

import jakarta.validation.constraints.*;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateCouponRequest {

    @NotBlank(message = "Coupon code is required")
    @Size(min = 3, max = 50)
    @Pattern(
        regexp = "^[a-zA-Z0-9_-]+$",
        message = "Coupon code contains invalid characters"
    )
    private String code;


    @Size(max = 500)
    private String description;


    @NotNull(message = "Discount type is required")
    private DiscountType discountType;


    @NotNull(message = "Discount value is required")
    @DecimalMin("0.01")
    @Digits(integer = 17, fraction = 2)
    private BigDecimal discountValue;


    @NotNull(message = "Minimum order amount is required")
    @DecimalMin("0.00")
    @Digits(integer = 17, fraction = 2)
    private BigDecimal minimumOrderAmount;


    @DecimalMin("0.01")
    @Digits(integer = 17, fraction = 2)
    private BigDecimal maximumDiscountAmount;


    @Positive(message = "Usage limit must be positive")
    private Integer usageLimit;


    @Positive(message = "Per-customer limit must be positive")
    private Integer perCustomerLimit;


    @NotNull(message = "Start date is required")
    private LocalDateTime startDate;


    @NotNull(message = "End date is required")
    private LocalDateTime endDate;

}