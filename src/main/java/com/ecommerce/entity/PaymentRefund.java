package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.RefundStatus;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "payment_refunds",
    indexes = {
        @Index(
            name = "idx_payment_refund_status",
            columnList = "refund_status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentRefund {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true,
            length = 50, updatable = false)
    private String refundNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id",
                nullable = false,
                updatable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_transaction_id",
                nullable = false,
                updatable = false)
    private PaymentTransaction paymentTransaction;

    @Column(nullable = false, unique = true,
            length = 100, updatable = false)
    private String idempotencyKey;

    @Column(unique = true, length = 255)
    private String gatewayRefundId;

    @Column(nullable = false, precision = 19,
            scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(nullable = false, length = 3,
            updatable = false)
    private String currency = "USD";

    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status",
            nullable = false,
            length = 30)
    private RefundStatus refundStatus =
            RefundStatus.INITIATED;

    @Column(nullable = false, length = 500,
            updatable = false)
    private String refundReason;

    @Column(length = 100)
    private String gatewayStatus;

    @Column(length = 100)
    private String failureCode;

    @Column(length = 500)
    private String failureReason;

    @Column(nullable = false, length = 255,
            updatable = false)
    private String requestedBy;

    private LocalDateTime processedAt;

    private LocalDateTime refundedAt;

    private LocalDateTime failedAt;

    private LocalDateTime cancelledAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private LocalDateTime updatedAt;

    @Version
    private Long version;

    @PrePersist
    public void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    public void onUpdate() {

        updatedAt = LocalDateTime.now();
    }
}