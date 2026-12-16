package com.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WishlistResponse {

    private Long customerId;

    private List<WishlistItemResponse> items;

    private long totalItems;

    private long availableItems;

    private long unavailableItems;

    private long discountedItems;

    private BigDecimal originalTotalValue;

    private BigDecimal totalPotentialSavings;

    private BigDecimal totalValue;

    private String currency;

    private boolean empty;

}