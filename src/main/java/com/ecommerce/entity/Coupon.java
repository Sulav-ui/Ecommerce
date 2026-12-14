package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.DiscountType;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "coupons",
    indexes = {
        @Index(
            name = "idx_coupon_availability",
            columnList = "active, is_deleted, start_date, end_date"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Coupon {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. COUPON INFORMATION
    // ==========================================

    @Column(
        nullable = false,
        unique = true,
        length = 50
    )
    private String code;

    @Column(length = 500)
    private String description;


    // ==========================================
    // 3. DISCOUNT CONFIGURATION
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "discount_type",
        nullable = false,
        length = 30
    )
    private DiscountType discountType;

    @Column(
        name = "discount_value",
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal discountValue;


    // ==========================================
    // 4. ORDER AMOUNT REQUIREMENTS
    // ==========================================

    @Column(
        name = "minimum_order_amount",
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal minimumOrderAmount =
            BigDecimal.ZERO;

    @Column(
        name = "maximum_discount_amount",
        precision = 19,
        scale = 2
    )
    private BigDecimal maximumDiscountAmount;


    // ==========================================
    // 5. COUPON USAGE LIMITS
    // ==========================================

    @Column(name = "usage_limit")
    private Integer usageLimit;

    @Column(name = "per_customer_limit")
    private Integer perCustomerLimit = 1;


    // ==========================================
    // 6. COUPON VALIDITY PERIOD
    // ==========================================

    @Column(
        name = "start_date",
        nullable = false
    )
    private LocalDateTime startDate;

    @Column(
        name = "end_date",
        nullable = false
    )
    private LocalDateTime endDate;


    // ==========================================
    // 7. COUPON STATUS
    // ==========================================

    @Column(nullable = false)
    private boolean active = true;

    @Column(
        name = "is_deleted",
        nullable = false
    )
    private boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;


    // ==========================================
    // 8. AUDIT TIMESTAMPS
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;


    // ==========================================
    // 9. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    private Long version;


    // ==========================================
    // 10. ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;

        this.updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }


    // ==========================================
    // 11. COUPON AVAILABILITY
    // ==========================================

    @Transient
    public boolean isAvailableAt(
            LocalDateTime currentTime) {

        if (currentTime == null
                || startDate == null
                || endDate == null) {

            return false;
        }

        return active
                && !deleted
                && !currentTime.isBefore(startDate)
                && currentTime.isBefore(endDate);
    }

}