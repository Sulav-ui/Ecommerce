package com.ecommerce.entity;

import java.time.LocalDateTime;

import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.WebhookEventStatus;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "payment_webhook_events",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_gateway_webhook_event",
            columnNames = {
                "payment_gateway",
                "gateway_event_id"
            }
        )
    },
    indexes = {
        @Index(
            name = "idx_webhook_status_retry",
            columnList = "event_status, next_retry_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentWebhookEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_gateway",
            nullable = false,
            length = 30,
            updatable = false)
    private PaymentGateway paymentGateway =
            PaymentGateway.STRIPE;

    @Column(name = "gateway_event_id",
            nullable = false,
            length = 255,
            updatable = false)
    private String gatewayEventId;

    @Column(nullable = false,
            length = 150,
            updatable = false)
    private String eventType;

    @Column(length = 255, updatable = false)
    private String gatewayObjectId;

    @Column(nullable = false, updatable = false)
    private boolean liveMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_status",
            nullable = false,
            length = 30)
    private WebhookEventStatus eventStatus =
            WebhookEventStatus.RECEIVED;

    @Column(nullable = false)
    private int processingAttempts = 0;

    @Column(length = 1000)
    private String errorMessage;

    @Column(updatable = false)
    private LocalDateTime gatewayEventCreatedAt;

    private LocalDateTime processingStartedAt;

    private LocalDateTime processedAt;

    private LocalDateTime lastAttemptAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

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