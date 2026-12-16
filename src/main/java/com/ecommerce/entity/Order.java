package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "orders",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_order_customer_idempotency",
            columnNames = {
                "customer_id",
                "idempotency_key"
            }
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {


    // ==========================================
    // 1. ORDER IDENTIFICATION
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
        nullable = false,
        unique = true,
        length = 50,
        updatable = false
    )
    private String orderNumber;

    @Column(
        name = "idempotency_key",
        nullable = false,
        length = 100,
        updatable = false
    )
    private String idempotencyKey;

    @Column(
        name = "checkout_address_id",
        nullable = false,
        updatable = false
    )
    private Long checkoutAddressId;


    // ==========================================
    // 2. CUSTOMER RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "customer_id",
        nullable = false,
        updatable = false
    )
    private Customer customer;


    // ==========================================
    // 3. CUSTOMER INFORMATION SNAPSHOT
    // ==========================================

    @Column(nullable = false, length = 100)
    private String customerFirstName;

    @Column(nullable = false, length = 100)
    private String customerLastName;

    @Column(nullable = false, length = 255)
    private String customerEmail;


    // ==========================================
    // 4. PRODUCT PRICING SNAPSHOT
    // ==========================================

    // Merchandise total before product discounts

    @Column(
        name = "original_subtotal",
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal originalSubtotal;


    // Total savings from product discounts

    @Column(
        name = "product_discount_amount",
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal productDiscountAmount;


    // Merchandise total after product discounts

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal subtotal;


    // ==========================================
    // 5. COUPON DISCOUNT INFORMATION
    // ==========================================

    @Column(
        name = "coupon_code",
        length = 50,
        updatable = false
    )
    private String couponCode;


    // Coupon discount only

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal discountAmount =
            BigDecimal.ZERO.setScale(2);


    // ==========================================
    // 6. SHIPPING AND TAX INFORMATION
    // ==========================================

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal shippingCharge =
            BigDecimal.ZERO.setScale(2);

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal taxAmount =
            BigDecimal.ZERO.setScale(2);


    // ==========================================
    // 7. FINAL PRICING INFORMATION
    // ==========================================

    // Combined product and coupon savings

    @Column(
        name = "total_savings",
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal totalSavings;


    // Final amount payable by customer

    @Column(
        nullable = false,
        precision = 19,
        scale = 2
    )
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency = "USD";


    // ==========================================
    // 8. ORDER STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus orderStatus =
            OrderStatus.PENDING_PAYMENT;


    // ==========================================
    // 9. PAYMENT INFORMATION
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus paymentStatus =
            PaymentStatus.INITIATED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod paymentMethod;


    // ==========================================
    // 10. CANCELLATION INFORMATION
    // ==========================================

    @Column(length = 500)
    private String cancellationReason;

    private LocalDateTime cancelledAt;


    // ==========================================
    // 11. ORDER LIFECYCLE TIMESTAMPS
    // ==========================================

    private LocalDateTime placedAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime processingAt;

    private LocalDateTime shippedAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;


    // ==========================================
    // 12. AUDIT TIMESTAMPS
    // ==========================================

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;


    // ==========================================
    // 13. ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        this.createdAt = now;

        this.updatedAt = now;

        initializePricingDefaults();
    }


    @PreUpdate
    public void onUpdate() {

        this.updatedAt = LocalDateTime.now();
    }


    // ==========================================
    // 14. INITIALIZE PRICING DEFAULTS
    // ==========================================

    private void initializePricingDefaults() {

        BigDecimal zero =
                BigDecimal.ZERO.setScale(2);


        // Initialize coupon discount

        if (this.discountAmount == null) {

            this.discountAmount = zero;
        }


        // Initialize shipping charge

        if (this.shippingCharge == null) {

            this.shippingCharge = zero;
        }


        // Initialize tax amount

        if (this.taxAmount == null) {

            this.taxAmount = zero;
        }


        // Support existing checkout logic during
        // product pricing integration.

        if (this.originalSubtotal == null) {

            this.originalSubtotal = this.subtotal;
        }


        // Initialize product discount amount

        if (this.productDiscountAmount == null) {

            if (this.originalSubtotal != null
                    && this.subtotal != null) {

                this.productDiscountAmount =
                        this.originalSubtotal.subtract(
                                this.subtotal
                        );

            } else {

                this.productDiscountAmount = zero;
            }
        }


        // Initialize combined savings

        if (this.totalSavings == null) {

            this.totalSavings =
                    this.productDiscountAmount.add(
                            this.discountAmount
                    );
        }


        // Initialize currency

        if (this.currency == null
                || this.currency.isBlank()) {

            this.currency = "USD";
        }
    }


    // ==========================================
    // 15. PRICING HELPER METHODS
    // ==========================================

    public boolean hasProductDiscount() {

        return this.productDiscountAmount != null
                && this.productDiscountAmount.signum() > 0;
    }


    public boolean hasCouponDiscount() {

        return this.discountAmount != null
                && this.discountAmount.signum() > 0;
    }


    public boolean hasAnyDiscount() {

        return hasProductDiscount()
                || hasCouponDiscount();
    }

}