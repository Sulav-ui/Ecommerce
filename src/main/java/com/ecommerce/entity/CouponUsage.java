package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.CouponUsageStatus;
import com.ecommerce.enums.DiscountType;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "coupon_usages",
    indexes = {
        @Index(
            name = "idx_coupon_usage_status",
            columnList = "coupon_id, usage_status"
        ),
        @Index(
            name = "idx_coupon_customer_usage",
            columnList = "coupon_id, customer_id, usage_status"
        ),
        @Index(
            name = "idx_coupon_usage_customer",
            columnList = "customer_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CouponUsage {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. COUPON RELATIONSHIP
    // ==========================================

    @ManyToOne(
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "coupon_id",
        nullable = false,
        updatable = false
    )
    private Coupon coupon;


    // ==========================================
    // 3. CUSTOMER RELATIONSHIP
    // ==========================================

    @ManyToOne(
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "customer_id",
        nullable = false,
        updatable = false
    )
    private Customer customer;


    // ==========================================
    // 4. ORDER RELATIONSHIP
    // ==========================================

    @OneToOne(
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "order_id",
        nullable = false,
        unique = true,
        updatable = false
    )
    private Order order;


    // ==========================================
    // 5. COUPON CODE SNAPSHOT
    // ==========================================

    @Column(
        name = "coupon_code",
        nullable = false,
        length = 50,
        updatable = false
    )
    private String couponCode;


    // ==========================================
    // 6. DISCOUNT CONFIGURATION SNAPSHOT
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "discount_type",
        nullable = false,
        length = 30,
        updatable = false
    )
    private DiscountType discountType;

    @Column(
        name = "discount_value",
        nullable = false,
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal discountValue;


    // ==========================================
    // 7. ORDER PRICING SNAPSHOT
    // ==========================================

    @Column(
        name = "order_subtotal",
        nullable = false,
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal orderSubtotal;

    @Column(
        name = "discount_amount",
        nullable = false,
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal discountAmount;


    // ==========================================
    // 8. COUPON USAGE STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "usage_status",
        nullable = false,
        length = 30
    )
    private CouponUsageStatus usageStatus =
            CouponUsageStatus.RESERVED;


    // ==========================================
    // 9. RESERVATION TIMESTAMP
    // ==========================================

    @Column(
        name = "reserved_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime reservedAt;


    // ==========================================
    // 10. REDEMPTION TIMESTAMP
    // ==========================================

    @Column(name = "redeemed_at")
    private LocalDateTime redeemedAt;


    // ==========================================
    // 11. RELEASE INFORMATION
    // ==========================================

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(
        name = "release_reason",
        length = 500
    )
    private String releaseReason;


    // ==========================================
    // 12. AUDIT TIMESTAMPS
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
    // 13. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    private Long version;


    // ==========================================
    // 14. ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;

        this.updatedAt = now;

        if (this.reservedAt == null) {

            this.reservedAt = now;
        }
    }

    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }


    // ==========================================
    // 15. CALCULATE DISCOUNTED SUBTOTAL
    // ==========================================

    @Transient
    public BigDecimal getDiscountedSubtotal() {

        return orderSubtotal.subtract(discountAmount);
    }


    // ==========================================
    // 16. CHECK WHETHER USAGE COUNTS
    // ==========================================

    @Transient
    public boolean isCountedTowardsLimit() {

        return usageStatus == CouponUsageStatus.RESERVED
                || usageStatus == CouponUsageStatus.REDEEMED;
    }

}