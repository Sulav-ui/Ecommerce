package com.ecommerce.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Entity
@Table(
    name = "wishlist",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_wishlist_customer_product",
            columnNames = {
                "customer_id",
                "product_id"
            }
        )
    },
    indexes = {
        @Index(
            name = "idx_wishlist_product",
            columnList = "product_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Wishlist {

    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. CUSTOMER RELATIONSHIP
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
    // 3. PRODUCT RELATIONSHIP
    // ==========================================

    @ManyToOne(
        fetch = FetchType.LAZY,
        optional = false
    )
    @JoinColumn(
        name = "product_id",
        nullable = false,
        updatable = false
    )
    private Product product;


    // ==========================================
    // 4. TIMESTAMP
    // ==========================================

    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;


    // ==========================================
    // 5. ENTITY LIFECYCLE
    // ==========================================

    @PrePersist
    public void onCreate() {

        this.createdAt = LocalDateTime.now();
    }

}