package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "order_items",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_order_product",
            columnNames = {"order_id", "product_id"}
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 1. ORDER RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "order_id",
        nullable = false,
        updatable = false
    )
    private Order order;


    // ==========================================
    // 2. PRODUCT RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "product_id",
        nullable = false,
        updatable = false
    )
    private Product product;


    // ==========================================
    // 3. HISTORICAL PRODUCT INFORMATION
    // ==========================================

    @Column(
        nullable = false,
        length = 200,
        updatable = false
    )
    private String productName;

    @Column(
        nullable = false,
        length = 100,
        updatable = false
    )
    private String sku;

    @Column(
        length = 1000,
        updatable = false
    )
    private String imageUrl;


    // ==========================================
    // 4. HISTORICAL PRICING INFORMATION
    // ==========================================

    // Original product price before discount
    @Column(
        name = "original_unit_price",
        precision = 12,
        scale = 2,
        updatable = false
    )
    private BigDecimal originalUnitPrice;


    // Effective product price at checkout
    @Column(
        nullable = false,
        precision = 12,
        scale = 2,
        updatable = false
    )
    private BigDecimal unitPrice;


    // Effective product discount percentage
    @Column(
        name = "discount_percentage",
        precision = 5,
        scale = 2,
        updatable = false
    )
    private BigDecimal discountPercentage;


    // Discount amount per unit
    @Column(
        name = "discount_amount",
        precision = 12,
        scale = 2,
        updatable = false
    )
    private BigDecimal discountAmount;


    // Purchased quantity
    @Column(
        nullable = false,
        updatable = false
    )
    private int quantity;


    // Original price multiplied by quantity
    @Column(
        name = "original_subtotal",
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal originalSubtotal;


    // Effective price multiplied by quantity
    @Column(
        nullable = false,
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal subtotal;


    // Total product discount savings
    @Column(
        name = "total_savings",
        precision = 19,
        scale = 2,
        updatable = false
    )
    private BigDecimal totalSavings;


    // ==========================================
    // 5. AUDIT INFORMATION
    // ==========================================

    @Column(
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;


    // ==========================================
    // 6. ENTITY LIFECYCLE
    // ==========================================

    @PrePersist
    public void onCreate() {

        this.createdAt = LocalDateTime.now();

        // Preserve compatibility with existing
        // order creation logic during integration.

        if (this.originalUnitPrice == null) {

            this.originalUnitPrice = this.unitPrice;
        }

        if (this.discountPercentage == null) {

            this.discountPercentage =
                    BigDecimal.ZERO.setScale(2);
        }

        if (this.discountAmount == null
                && this.originalUnitPrice != null
                && this.unitPrice != null) {

            this.discountAmount =
                    this.originalUnitPrice.subtract(
                            this.unitPrice
                    );
        }

        if (this.originalSubtotal == null
                && this.originalUnitPrice != null) {

            this.originalSubtotal =
                    this.originalUnitPrice.multiply(
                            BigDecimal.valueOf(this.quantity)
                    );
        }

        if (this.totalSavings == null
                && this.originalSubtotal != null
                && this.subtotal != null) {

            this.totalSavings =
                    this.originalSubtotal.subtract(
                            this.subtotal
                    );
        }
    }


    // ==========================================
    // 7. PRICING HELPER METHODS
    // ==========================================

    public boolean hasProductDiscount() {

        return this.discountAmount != null
                && this.discountAmount.signum() > 0;
    }

}