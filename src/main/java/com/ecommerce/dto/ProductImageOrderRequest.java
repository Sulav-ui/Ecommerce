package com.ecommerce.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class ProductImageOrderRequest {


    @NotEmpty(
            message = "Image IDs are required"
    )
    @Size(
            max = 10,
            message = "Maximum 10 images are allowed"
    )
    private List<
            @NotNull
            @Positive
            Long
            > imageIds;

}