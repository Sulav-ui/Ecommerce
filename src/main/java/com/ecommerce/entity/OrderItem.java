package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "order_items",
        uniqueConstraints = {
            @UniqueConstraint(
                name = "uk_order_product",
                columnNames = {"order_id", "product_id"}
            )
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Order relationship
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id",
            nullable = false, updatable = false)
    private Order order;

    // Product relationship
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id",
            nullable = false, updatable = false)
    private Product product;

    // Historical product information
    @Column(nullable = false, length = 200,
            updatable = false)
    private String productName;

    @Column(nullable = false, length = 100,
            updatable = false)
    private String sku;

    @Column(length = 1000, updatable = false)
    private String imageUrl;

    // Historical pricing information
    @Column(nullable = false, precision = 12,
            scale = 2, updatable = false)
    private BigDecimal unitPrice;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(nullable = false, precision = 19,
            scale = 2, updatable = false)
    private BigDecimal subtotal;

    // Audit timestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {

        this.createdAt = LocalDateTime.now();
    }
}