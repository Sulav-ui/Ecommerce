package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
public class ProductRequest {


    // ==========================================
    // 1. BASIC PRODUCT INFORMATION
    // ==========================================

    @NotBlank(message = "Product name is required")
    @Size(
            max = 200,
            message = "Product name must not exceed 200 characters"
    )
    private String name;


    @NotBlank(message = "SKU is required")
    @Size(
            max = 100,
            message = "SKU must not exceed 100 characters"
    )
    private String sku;


    @Size(
            max = 2000,
            message = "Description must not exceed 2000 characters"
    )
    private String description;


    // ==========================================
    // 2. PRODUCT PRICING
    // ==========================================

    @NotNull(message = "Price is required")
    @DecimalMin(
            value = "0.01",
            message = "Price must be greater than zero"
    )
    @Digits(
            integer = 10,
            fraction = 2,
            message = "Price must have up to 10 integer digits "
                    + "and 2 decimal places"
    )
    private BigDecimal price;


    // ==========================================
    // 3. PRODUCT DISCOUNT CONFIGURATION
    // ==========================================

    @DecimalMin(
            value = "0.00",
            message = "Discount percentage cannot be negative"
    )
    @DecimalMax(
            value = "90.00",
            message = "Discount percentage cannot exceed 90%"
    )
    @Digits(
            integer = 3,
            fraction = 2,
            message = "Discount percentage must have "
                    + "at most 2 decimal places"
    )
    private BigDecimal discountPercentage;


    private Boolean discountActive;


    private LocalDateTime discountStartDate;


    private LocalDateTime discountEndDate;


    // ==========================================
    // 4. PRODUCT BRAND AND IMAGE
    // ==========================================

    @Size(
            max = 100,
            message = "Brand must not exceed 100 characters"
    )
    private String brand;


    @Size(
            max = 1000,
            message = "Image URL must not exceed 1000 characters"
    )
    private String imageUrl;


    // ==========================================
    // 5. PRODUCT CATEGORY
    // ==========================================

    @NotNull(message = "Category ID is required")
    @Positive(message = "Category ID must be positive")
    private Long categoryId;

}