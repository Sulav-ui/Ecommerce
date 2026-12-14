package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.DiscountType;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CouponResponse {

    private Long id;

    private String code;

    private String description;

    private DiscountType discountType;

    private BigDecimal discountValue;

    private BigDecimal minimumOrderAmount;

    private BigDecimal maximumDiscountAmount;

    private Integer usageLimit;

    private Integer perCustomerLimit;


    // ==========================================
    // USAGE STATISTICS
    // ==========================================

    private long totalUsageRecords;

    private long reservedCount;

    private long redeemedCount;

    private long releasedCount;

    private long countedUsages;

    private Long remainingUsages;

    private BigDecimal totalRedeemedDiscount;


    // ==========================================
    // VALIDITY AND AVAILABILITY
    // ==========================================

    private LocalDateTime startDate;

    private LocalDateTime endDate;

    private boolean active;

    private boolean available;

    private boolean expired;

    private boolean upcoming;


    // ==========================================
    // SOFT DELETION
    // ==========================================

    private boolean deleted;

    private LocalDateTime deletedAt;


    // ==========================================
    // AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}