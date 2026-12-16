package com.ecommerce.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class ProductFilterRequest {


    // ==========================================
    // SEARCH FILTERS
    // ==========================================

    @Size(
            max = 200,
            message = "Search keyword cannot exceed 200 characters"
    )
    private String keyword;


    @Positive(message = "Category ID must be positive")
    private Long categoryId;


    @Size(
            max = 100,
            message = "Brand cannot exceed 100 characters"
    )
    private String brand;


    // ==========================================
    // PRICE FILTERS
    // ==========================================

    @DecimalMin(
            value = "0.00",
            message = "Minimum price cannot be negative"
    )
    private BigDecimal minPrice;


    @DecimalMin(
            value = "0.00",
            message = "Maximum price cannot be negative"
    )
    private BigDecimal maxPrice;


    // ==========================================
    // RATING FILTER
    // ==========================================

    @DecimalMin(
            value = "1.00",
            message = "Minimum rating must be at least 1"
    )
    @DecimalMax(
            value = "5.00",
            message = "Minimum rating cannot exceed 5"
    )
    private BigDecimal minRating;


    // ==========================================
    // AVAILABILITY FILTERS
    // ==========================================

    private Boolean inStock;


    private Boolean lowStock;


    // ==========================================
    // DISCOUNT FILTERS
    // ==========================================

    private Boolean discounted;


    @DecimalMin(
            value = "0.00",
            message = "Minimum discount cannot be negative"
    )
    @DecimalMax(
            value = "90.00",
            message = "Minimum discount cannot exceed 90%"
    )
    private BigDecimal minDiscountPercentage;


    // ==========================================
    // PAGINATION
    // ==========================================

    @Min(
            value = 0,
            message = "Page number cannot be negative"
    )
    private int page = 0;


    @Min(
            value = 1,
            message = "Page size must be at least 1"
    )
    @Max(
            value = 100,
            message = "Page size cannot exceed 100"
    )
    private int size = 20;


    // ==========================================
    // SORTING
    // ==========================================

    private String sortBy = "createdAt";


    private String sortDirection = "desc";

}