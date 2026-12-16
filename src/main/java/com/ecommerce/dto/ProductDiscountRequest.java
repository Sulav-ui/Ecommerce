package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductDiscountRequest {


    @NotNull(message = "Discount percentage is required")
    @DecimalMin(
            value = "0.00",
            message = "Discount cannot be negative"
    )
    @DecimalMax(
            value = "90.00",
            message = "Discount cannot exceed 90%"
    )
    @Digits(
            integer = 3,
            fraction = 2,
            message = "Invalid discount percentage format"
    )
    private BigDecimal discountPercentage;


    @NotNull(message = "Discount active status is required")
    private Boolean discountActive;


    private LocalDateTime discountStartDate;


    private LocalDateTime discountEndDate;

}