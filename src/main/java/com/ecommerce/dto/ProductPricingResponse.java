package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductPricingResponse {


    private BigDecimal originalPrice;


    private BigDecimal effectivePrice;


    private BigDecimal discountPercentage;


    private BigDecimal discountAmount;


    private boolean discountActive;


    private boolean discountEffective;


    private LocalDateTime discountStartDate;


    private LocalDateTime discountEndDate;


    private String currency;

}