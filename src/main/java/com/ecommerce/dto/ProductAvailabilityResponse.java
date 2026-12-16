package com.ecommerce.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductAvailabilityResponse {


    private int availableQuantity;


    private String stockStatus;


    private boolean inStock;


    private boolean lowStock;


    private boolean productAvailable;


    private boolean canAddToCart;

}