package com.ecommerce.dto;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class WishlistResponse {

    // ==========================================
    // 1. CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;


    // ==========================================
    // 2. WISHLIST ITEMS
    // ==========================================

    private List<WishlistItemResponse> items;


    // ==========================================
    // 3. WISHLIST SUMMARY
    // ==========================================

    private long totalItems;

    private long availableItems;

    private long unavailableItems;

    private boolean empty;

}