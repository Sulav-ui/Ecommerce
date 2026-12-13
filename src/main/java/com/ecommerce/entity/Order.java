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
@Table(name = "orders",
uniqueConstraints = {
    @UniqueConstraint(
        name = "uk_order_customer_idempotency",
        columnNames = {
            "customer_id",
            "idempotency_key"
        }
    )
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true,
            length = 50, updatable = false)
    private String orderNumber;
    
    @Column(name = "idempotency_key",
            nullable = false,
            length = 100,
            updatable = false)
    private String idempotencyKey;
    
    @Column(name = "checkout_address_id",
            nullable = false,
            updatable = false)
    private Long checkoutAddressId;

    // Customer relationship
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id",
            nullable = false, updatable = false)
    private Customer customer;

    // Customer information snapshot
    @Column(nullable = false, length = 100)
    private String customerFirstName;

    @Column(nullable = false, length = 100)
    private String customerLastName;

    @Column(nullable = false, length = 255)
    private String customerEmail;

    // Pricing information
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal shippingCharge = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency = "USD";

    // Order status
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus orderStatus =
            OrderStatus.PENDING_PAYMENT;

    // Payment information
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentStatus paymentStatus =
            PaymentStatus.INITIATED;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    // Cancellation information
    @Column(length = 500)
    private String cancellationReason;

    private LocalDateTime cancelledAt;

    // Order lifecycle timestamps
    private LocalDateTime placedAt;

    private LocalDateTime confirmedAt;

    private LocalDateTime processingAt;

    private LocalDateTime shippedAt;

    private LocalDateTime outForDeliveryAt;

    private LocalDateTime deliveredAt;

    // Audit timestamps
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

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
}