package com.ecommerce.dto;

import java.time.LocalDateTime;

import com.ecommerce.enums.ReviewStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReviewResponse {

    // ==========================================
    // 1. REVIEW INFORMATION
    // ==========================================

    private Long id;


    // ==========================================
    // 2. CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;

    private String customerName;


    // ==========================================
    // 3. PRODUCT INFORMATION
    // ==========================================

    private Long productId;

    private String productName;

    private String productSku;

    private String productImageUrl;


    // ==========================================
    // 4. REVIEW CONTENT
    // ==========================================

    private int rating;

    private String title;

    private String comment;


    // ==========================================
    // 5. REVIEW STATUS
    // ==========================================

    private ReviewStatus reviewStatus;

    private boolean verifiedPurchase;


    // ==========================================
    // 6. MODERATION INFORMATION
    // ==========================================

    private String rejectionReason;

    private String moderatedBy;

    private LocalDateTime moderatedAt;


    // ==========================================
    // 7. SOFT DELETE INFORMATION
    // ==========================================

    private boolean deleted;

    private LocalDateTime deletedAt;


    // ==========================================
    // 8. AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}