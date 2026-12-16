package com.ecommerce.dto;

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
public class ProductImageUpdateRequest {


    @Size(
            max = 255,
            message = "Alternative text cannot exceed 255 characters"
    )
    private String altText;


    @PositiveOrZero(
            message = "Display order cannot be negative"
    )
    private Integer displayOrder;


    private Boolean primaryImage;

}