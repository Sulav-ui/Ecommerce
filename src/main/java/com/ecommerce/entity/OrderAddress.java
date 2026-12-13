package com.ecommerce.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "order_addresses")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Order relationship
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id",
            nullable = false,
            unique = true,
            updatable = false)
    private Order order;

    // Shipping information snapshot
    @Column(nullable = false, length = 100,
            updatable = false)
    private String fullName;

    @Column(nullable = false, length = 20,
            updatable = false)
    private String phone;

    @Column(nullable = false, length = 255,
            updatable = false)
    private String addressLine1;

    @Column(length = 255, updatable = false)
    private String addressLine2;

    @Column(nullable = false, length = 100,
            updatable = false)
    private String city;

    @Column(nullable = false, length = 100,
            updatable = false)
    private String state;

    @Column(nullable = false, length = 20,
            updatable = false)
    private String postalCode;

    @Column(nullable = false, length = 100,
            updatable = false)
    private String country;

    // Audit timestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void onCreate() {

        this.createdAt = LocalDateTime.now();
    }
}