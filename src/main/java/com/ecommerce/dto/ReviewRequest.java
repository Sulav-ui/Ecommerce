package com.ecommerce.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewRequest {

    @NotNull(message = "Product ID is required")
    @Positive(message = "Product ID must be positive")
    private Long productId;


    @NotNull(message = "Rating is required")
    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating cannot exceed 5")
    private Integer rating;


    @NotBlank(message = "Review title is required")
    @Size(
        max = 150,
        message = "Review title cannot exceed 150 characters"
    )
    private String title;


    @NotBlank(message = "Review comment is required")
    @Size(
        max = 2000,
        message = "Review comment cannot exceed 2000 characters"
    )
    private String comment;

}