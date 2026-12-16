package com.ecommerce.dto;

import jakarta.validation.constraints.NotBlank;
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
public class ProductImageRequest {


    @NotBlank(message = "Image URL is required")
    @Size(
            max = 1000,
            message = "Image URL cannot exceed 1000 characters"
    )
    private String imageUrl;


    @Size(
            max = 255,
            message = "Alternative text cannot exceed 255 characters"
    )
    private String altText;


    private boolean primaryImage = false;


    @PositiveOrZero(
            message = "Display order cannot be negative"
    )
    private Integer displayOrder;

}