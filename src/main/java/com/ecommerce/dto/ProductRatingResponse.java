package com.ecommerce.dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductRatingResponse {

    // ==========================================
    // 1. PRODUCT INFORMATION
    // ==========================================

    private Long productId;

    private String productName;


    // ==========================================
    // 2. RATING SUMMARY
    // ==========================================

    private BigDecimal averageRating;

    private long totalReviews;

    private boolean hasReviews;


    // ==========================================
    // 3. RATING DISTRIBUTION
    // ==========================================

    private List<RatingDistributionResponse>
            ratingDistribution;

}