package com.ecommerce.dto;

import java.time.LocalDateTime;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PublicReviewResponse {

    // ==========================================
    // 1. REVIEW INFORMATION
    // ==========================================

    private Long id;

    private Long productId;


    // ==========================================
    // 2. PUBLIC CUSTOMER INFORMATION
    // ==========================================

    private String reviewerName;


    // ==========================================
    // 3. REVIEW CONTENT
    // ==========================================

    private int rating;

    private String title;

    private String comment;

    private boolean verifiedPurchase;


    // ==========================================
    // 4. TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}