package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    @Column(nullable = false, length = 200)
    private String name;


    @Column(nullable = false, unique = true, length = 100)
    private String sku;


    @Column(length = 2000)
    private String description;


    // ==========================================
    // PRODUCT PRICING
    // ==========================================

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;


    @Column(
            name = "discount_percentage",
            nullable = false,
            precision = 5,
            scale = 2
    )
    private BigDecimal discountPercentage = BigDecimal.ZERO;


    @Column(name = "discount_active", nullable = false)
    private boolean discountActive = false;


    @Column(name = "discount_start_date")
    private LocalDateTime discountStartDate;


    @Column(name = "discount_end_date")
    private LocalDateTime discountEndDate;


    // ==========================================
    // PRODUCT INFORMATION
    // ==========================================

    @Column(length = 100)
    private String brand;


    @Column(length = 1000)
    private String imageUrl;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;


    // ==========================================
    // PRODUCT STATUS
    // ==========================================

    @Column(nullable = false)
    private boolean active = true;


    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;


    // ==========================================
    // AUDIT FIELDS
    // ==========================================

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;


    @Column(nullable = false)
    private LocalDateTime updatedAt;


    private LocalDateTime deletedAt;


    // ==========================================
    // ENTITY LIFECYCLE METHODS
    // ==========================================

    @PrePersist
    public void onCreate() {

        createdAt = LocalDateTime.now();

        updatedAt = createdAt;

        initializeDiscountDefaults();

    }


    @PreUpdate
    public void onUpdate() {

        updatedAt = LocalDateTime.now();

        initializeDiscountDefaults();

    }


    // ==========================================
    // DISCOUNT DEFAULT VALUES
    // ==========================================

    private void initializeDiscountDefaults() {

        if (discountPercentage == null) {

            discountPercentage = BigDecimal.ZERO;

        }

    }

}