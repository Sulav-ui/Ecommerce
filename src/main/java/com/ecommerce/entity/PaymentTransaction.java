package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.PaymentTransactionStatus;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "payment_transactions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_payment_attempt",
            columnNames = {
                "payment_id",
                "attempt_number"
            }
        )
    },
    indexes = {
        @Index(
            name = "idx_payment_transaction_status",
            columnList = "transaction_status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true,
            length = 50, updatable = false)
    private String transactionNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id",
                nullable = false,
                updatable = false)
    private Payment payment;

    @Column(name = "attempt_number",
            nullable = false,
            updatable = false)
    private int attemptNumber;

    @Column(nullable = false, unique = true,
            length = 100, updatable = false)
    private String idempotencyKey;

    @Column(unique = true, length = 255)
    private String gatewayPaymentIntentId;

    @Column(unique = true, length = 255)
    private String gatewayChargeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_status",
            nullable = false,
            length = 30)
    private PaymentTransactionStatus transactionStatus =
            PaymentTransactionStatus.INITIATED;

    @Column(nullable = false, precision = 19,
            scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(nullable = false, length = 3,
            updatable = false)
    private String currency = "USD";

    @Column(length = 100)
    private String gatewayStatus;

    @Column(length = 100)
    private String failureCode;

    @Column(length = 500)
    private String failureReason;

    private LocalDateTime processingAt;

    private LocalDateTime succeededAt;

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