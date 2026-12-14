package com.ecommerce.dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RatingDistributionResponse {

    private int rating;

    private long count;

    private BigDecimal percentage;

}