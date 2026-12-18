package com.ecommerce.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "order_cancellations",

        uniqueConstraints = {

                @UniqueConstraint(
                        name = "uk_cancellation_order",
                        columnNames = "order_id"
                ),

                @UniqueConstraint(
                        name = "uk_cancellation_number",
                        columnNames = "cancellation_number"
                ),

                @UniqueConstraint(
                        name = "uk_cancellation_idempotency",
                        columnNames = "idempotency_key"
                )
        },

        indexes = {

                @Index(
                        name = "idx_cancellation_status",
                        columnList = "cancellation_status"
                ),

                @Index(
                        name = "idx_cancellation_requested_by",
                        columnList = "requested_by_customer_id"
                ),

                @Index(
                        name = "idx_cancellation_requested_at",
                        columnList = "requested_at"
                ),

                @Index(
                        name = "idx_cancellation_reconciliation",
                        columnList =
                                "cancellation_status,next_retry_at"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderCancellation {


    // ==========================================
    // 1. PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;


    // ==========================================
    // 2. CANCELLATION IDENTIFICATION
    // ==========================================

    @Column(
            name = "cancellation_number",
            nullable = false,
            updatable = false,
            length = 50
    )
    private String cancellationNumber;

    @Column(
            name = "idempotency_key",
            nullable = false,
            updatable = false,
            length = 100
    )
    private String idempotencyKey;


    // ==========================================
    // 3. ORDER RELATIONSHIP
    // ==========================================

    @OneToOne(
            fetch = FetchType.LAZY,
            optional = false
    )
    @JoinColumn(
            name = "order_id",
            nullable = false,
            updatable = false
    )
    private Order order;


    // ==========================================
    // 4. REQUESTER INFORMATION
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "requested_by_customer_id",
            updatable = false
    )
    private Customer requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "requested_by_type",
            nullable = false,
            updatable = false,
            length = 30
    )
    private CancellationRequestedBy requestedByType;


    // ==========================================
    // 5. CANCELLATION REASON
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
            name = "cancellation_reason",
            nullable = false,
            updatable = false,
            length = 50
    )
    private CancellationReason cancellationReason;

    @Column(
            name = "reason_description",
            updatable = false,
            length = 1000
    )
    private String reasonDescription;


    // ==========================================
    // 6. CANCELLATION STATUS
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
            name = "cancellation_status",
            nullable = false,
            length = 30
    )
    private OrderCancellationStatus cancellationStatus =
            OrderCancellationStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(
            name = "original_order_status",
            nullable = false,
            updatable = false,
            length = 30
    )
    private OrderStatus originalOrderStatus;


    // ==========================================
    // 7. PAYMENT AND REFUND INFORMATION
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
            name = "payment_id",
            updatable = false
    )
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_refund_id")
    private PaymentRefund paymentRefund;

    @Column(
            name = "original_paid_amount",
            nullable = false,
            updatable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal originalPaidAmount =
            BigDecimal.ZERO;

    @Column(
            name = "previously_refunded_amount",
            nullable = false,
            updatable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal previouslyRefundedAmount =
            BigDecimal.ZERO;

    @Column(
            name = "refund_amount",
            nullable = false,
            updatable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal refundAmount =
            BigDecimal.ZERO;

    @Column(
            name = "confirmed_refund_amount",
            nullable = false,
            precision = 19,
            scale = 2
    )
    private BigDecimal confirmedRefundAmount =
            BigDecimal.ZERO;

    @Column(
            name = "currency",
            nullable = false,
            updatable = false,
            length = 3
    )
    private String currency = "USD";

    @Column(
            name = "refund_idempotency_key",
            length = 100
    )
    private String refundIdempotencyKey;

    @Column(
            name = "refund_required",
            nullable = false,
            updatable = false
    )
    private boolean refundRequired = false;

    @Column(
            name = "refund_confirmed",
            nullable = false
    )
    private boolean refundConfirmed = false;


    // ==========================================
    // 8. SHIPMENT COORDINATION
    // ==========================================

    @Column(
            name = "dispatch_blocked",
            nullable = false
    )
    private boolean dispatchBlocked = true;

    @Column(
            name = "shipment_cancelled",
            nullable = false
    )
    private boolean shipmentCancelled = false;

    @Column(name = "shipment_cancelled_at")
    private LocalDateTime shipmentCancelledAt;


    // ==========================================
    // 9. INVENTORY RESTORATION
    // ==========================================

    @Column(
            name = "inventory_restored",
            nullable = false
    )
    private boolean inventoryRestored = false;

    @Column(name = "inventory_restored_at")
    private LocalDateTime inventoryRestoredAt;


    // ==========================================
    // 10. FAILURE AND RECOVERY INFORMATION
    // ==========================================

    @Column(
            name = "failure_code",
            length = 100
    )
    private String failureCode;

    @Column(
            name = "failure_reason",
            length = 1000
    )
    private String failureReason;

    @Column(
            name = "rejection_reason",
            length = 1000
    )
    private String rejectionReason;

    @Column(
            name = "retry_count",
            nullable = false
    )
    private int retryCount = 0;

    @Column(name = "last_retry_at")
    private LocalDateTime lastRetryAt;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    @Column(name = "last_reconciled_at")
    private LocalDateTime lastReconciledAt;

    @Column(
            name = "manual_review_required",
            nullable = false
    )
    private boolean manualReviewRequired = false;


    // ==========================================
    // 11. PROCESSING TIMESTAMPS
    // ==========================================

    @Column(
            name = "requested_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime requestedAt;

    @Column(name = "processing_started_at")
    private LocalDateTime processingStartedAt;

    @Column(name = "refund_initiated_at")
    private LocalDateTime refundInitiatedAt;

    @Column(name = "refund_confirmed_at")
    private LocalDateTime refundConfirmedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    @Column(name = "rejected_at")
    private LocalDateTime rejectedAt;


    // ==========================================
    // 12. AUDIT TIMESTAMPS
    // ==========================================

    @Column(
            name = "created_at",
            nullable = false,
            updatable = false
    )
    private LocalDateTime createdAt;

    @Column(
            name = "updated_at",
            nullable = false
    )
    private LocalDateTime updatedAt;


    // ==========================================
    // 13. OPTIMISTIC LOCKING
    // ==========================================

    @Version
    @Column(
            name = "version",
            nullable = false
    )
    private Long version;


    // ==========================================
    // 14. PRE-PERSIST
    // ==========================================

    @PrePersist
    protected void onCreate() {

        LocalDateTime now = LocalDateTime.now();

        if (requestedAt == null) {

            requestedAt = now;
        }

        if (createdAt == null) {

            createdAt = now;
        }

        updatedAt = now;

        if (cancellationStatus == null) {

            cancellationStatus =
                    OrderCancellationStatus.REQUESTED;
        }

        if (currency == null || currency.isBlank()) {

            currency = "USD";
        }

        if (originalPaidAmount == null) {

            originalPaidAmount = BigDecimal.ZERO;
        }

        if (previouslyRefundedAmount == null) {

            previouslyRefundedAmount = BigDecimal.ZERO;
        }

        if (refundAmount == null) {

            refundAmount = BigDecimal.ZERO;
        }

        if (confirmedRefundAmount == null) {

            confirmedRefundAmount = BigDecimal.ZERO;
        }

        validateEntityState();
    }


    // ==========================================
    // 15. PRE-UPDATE
    // ==========================================

    @PreUpdate
    protected void onUpdate() {

        updatedAt = LocalDateTime.now();

        validateEntityState();
    }


    // ==========================================
    // 16. VALIDATE ENTITY STATE
    // ==========================================

    private void validateEntityState() {

        if (order == null) {

            throw new IllegalStateException(
                    "Cancellation order is required"
            );
        }

        if (cancellationNumber == null
                || cancellationNumber.isBlank()) {

            throw new IllegalStateException(
                    "Cancellation number is required"
            );
        }

        if (idempotencyKey == null
                || idempotencyKey.isBlank()) {

            throw new IllegalStateException(
                    "Cancellation idempotency key is required"
            );
        }

        if (requestedByType == null) {

            throw new IllegalStateException(
                    "Cancellation requester type is required"
            );
        }

        if (requestedByType
                != CancellationRequestedBy.SYSTEM
                && requestedBy == null) {

            throw new IllegalStateException(
                    "Cancellation requester is required"
            );
        }

        if (cancellationReason == null) {

            throw new IllegalStateException(
                    "Cancellation reason is required"
            );
        }

        if (requestedByType
                == CancellationRequestedBy.CUSTOMER
                && !cancellationReason.isCustomerSelectable()) {

            throw new IllegalStateException(
                    "Cancellation reason is not available to customers"
            );
        }

        if (cancellationReason.requiresDescription()
                && (reasonDescription == null
                || reasonDescription.isBlank())) {

            throw new IllegalStateException(
                    "Additional cancellation description is required"
            );
        }

        if (originalOrderStatus == null) {

            throw new IllegalStateException(
                    "Original order status is required"
            );
        }

        if (cancellationStatus == null) {

            throw new IllegalStateException(
                    "Cancellation status is required"
            );
        }

        validateRefundAmounts();

        validateProcessingState();
    }


    // ==========================================
    // 17. VALIDATE REFUND AMOUNTS
    // ==========================================

    private void validateRefundAmounts() {

        if (originalPaidAmount == null
                || previouslyRefundedAmount == null
                || refundAmount == null
                || confirmedRefundAmount == null) {

            throw new IllegalStateException(
                    "Cancellation financial amounts are required"
            );
        }

        if (originalPaidAmount.signum() < 0
                || previouslyRefundedAmount.signum() < 0
                || refundAmount.signum() < 0
                || confirmedRefundAmount.signum() < 0) {

            throw new IllegalStateException(
                    "Cancellation amounts cannot be negative"
            );
        }

        if (previouslyRefundedAmount.compareTo(
                originalPaidAmount) > 0) {

            throw new IllegalStateException(
                    "Previously refunded amount exceeds paid amount"
            );
        }

        BigDecimal remainingAmount =
                originalPaidAmount.subtract(
                        previouslyRefundedAmount
                );

        if (refundAmount.compareTo(remainingAmount) != 0) {

            throw new IllegalStateException(
                    "Cancellation refund must equal "
                    + "the remaining paid amount"
            );
        }

        if (confirmedRefundAmount.compareTo(
                refundAmount) > 0) {

            throw new IllegalStateException(
                    "Confirmed refund exceeds requested refund"
            );
        }

        if (refundRequired
                != (refundAmount.signum() > 0)) {

            throw new IllegalStateException(
                    "Refund requirement does not match refund amount"
            );
        }

        if (originalPaidAmount.signum() > 0
                && payment == null) {

            throw new IllegalStateException(
                    "Payment record is required for a paid order"
            );
        }

        if (refundConfirmed && !refundRequired) {

            throw new IllegalStateException(
                    "Refund confirmation is not required"
            );
        }

        if (refundConfirmed
                && confirmedRefundAmount.compareTo(
                        refundAmount) != 0) {

            throw new IllegalStateException(
                    "Required refund has not been fully confirmed"
            );
        }

        if (refundConfirmed && refundConfirmedAt == null) {

            throw new IllegalStateException(
                    "Refund confirmation timestamp is required"
            );
        }

        if (!"USD".equals(currency)) {

            throw new IllegalStateException(
                    "Unsupported cancellation currency"
            );
        }
    }


    // ==========================================
    // 18. VALIDATE PROCESSING STATE
    // ==========================================

    private void validateProcessingState() {

        if (retryCount < 0) {

            throw new IllegalStateException(
                    "Cancellation retry count cannot be negative"
            );
        }

        if (inventoryRestored
                && inventoryRestoredAt == null) {

            throw new IllegalStateException(
                    "Inventory restoration timestamp is required"
            );
        }

        if (shipmentCancelled
                && shipmentCancelledAt == null) {

            throw new IllegalStateException(
                    "Shipment cancellation timestamp is required"
            );
        }

        if (cancellationStatus.isInProgress()
                && !dispatchBlocked) {

            throw new IllegalStateException(
                    "Dispatch must remain blocked "
                    + "during cancellation processing"
            );
        }

        if (cancellationStatus
                == OrderCancellationStatus.REFUND_PENDING) {

            if (!refundRequired || refundConfirmed) {

                throw new IllegalStateException(
                        "Invalid pending refund state"
                );
            }
        }

        if (cancellationStatus
                == OrderCancellationStatus.COMPLETED) {

            if (completedAt == null) {

                throw new IllegalStateException(
                        "Cancellation completion timestamp is required"
                );
            }

            if (!isFinanciallyReconciled()) {

                throw new IllegalStateException(
                        "Cancellation refund has not been reconciled"
                );
            }

            if (!inventoryRestored) {

                throw new IllegalStateException(
                        "Purchased inventory must be restored"
                );
            }

            if (!dispatchBlocked) {

                throw new IllegalStateException(
                        "Cancelled order cannot be dispatched"
                );
            }
        }

        if (cancellationStatus
                == OrderCancellationStatus.FAILED) {

            if (failedAt == null) {

                throw new IllegalStateException(
                        "Cancellation failure timestamp is required"
                );
            }

            if (failureReason == null
                    || failureReason.isBlank()) {

                throw new IllegalStateException(
                        "Cancellation failure reason is required"
                );
            }

            if (!dispatchBlocked) {

                throw new IllegalStateException(
                        "Failed cancellation requires reconciliation "
                        + "before dispatch can resume"
                );
            }
        }

        if (cancellationStatus
                == OrderCancellationStatus.REJECTED) {

            if (rejectedAt == null) {

                throw new IllegalStateException(
                        "Cancellation rejection timestamp is required"
                );
            }

            if (rejectionReason == null
                    || rejectionReason.isBlank()) {

                throw new IllegalStateException(
                        "Cancellation rejection reason is required"
                );
            }

            if (dispatchBlocked
                    || inventoryRestored
                    || refundConfirmed
                    || shipmentCancelled
                    || paymentRefund != null
                    || refundInitiatedAt != null
                    || refundIdempotencyKey != null
                    || confirmedRefundAmount.signum() > 0) {

                throw new IllegalStateException(
                        "Cancellation with processing effects "
                        + "cannot be rejected"
                );
            }
        }
    }


    // ==========================================
    // 19. CHECK REQUESTED STATUS
    // ==========================================

    public boolean isRequested() {

        return cancellationStatus
                == OrderCancellationStatus.REQUESTED;
    }


    // ==========================================
    // 20. CHECK PROCESSING STATUS
    // ==========================================

    public boolean isProcessing() {

        return cancellationStatus
                == OrderCancellationStatus.PROCESSING;
    }


    // ==========================================
    // 21. CHECK REFUND PENDING
    // ==========================================

    public boolean isRefundPending() {

        return cancellationStatus
                == OrderCancellationStatus.REFUND_PENDING;
    }


    // ==========================================
    // 22. CHECK COMPLETED STATUS
    // ==========================================

    public boolean isCompleted() {

        return cancellationStatus
                == OrderCancellationStatus.COMPLETED;
    }


    // ==========================================
    // 23. CHECK FAILED STATUS
    // ==========================================

    public boolean isFailed() {

        return cancellationStatus
                == OrderCancellationStatus.FAILED;
    }


    // ==========================================
    // 24. CHECK REJECTED STATUS
    // ==========================================

    public boolean isRejected() {

        return cancellationStatus
                == OrderCancellationStatus.REJECTED;
    }


    // ==========================================
    // 25. CHECK TERMINAL STATUS
    // ==========================================

    public boolean isTerminal() {

        return cancellationStatus != null
                && cancellationStatus.isTerminal();
    }


    // ==========================================
    // 26. CHECK CANCELLATION IN PROGRESS
    // ==========================================

    public boolean isInProgress() {

        return cancellationStatus != null
                && cancellationStatus.isInProgress();
    }


    // ==========================================
    // 27. CHECK FINANCIAL RECONCILIATION
    // ==========================================

    public boolean isFinanciallyReconciled() {

        if (!refundRequired) {

            return refundAmount != null
                    && refundAmount.signum() == 0;
        }

        return refundConfirmed
                && confirmedRefundAmount != null
                && refundAmount != null
                && confirmedRefundAmount.compareTo(
                        refundAmount) == 0;
    }


    // ==========================================
    // 28. GET REMAINING REFUND AMOUNT
    // ==========================================

    public BigDecimal getRemainingRefundAmount() {

        if (refundAmount == null
                || confirmedRefundAmount == null) {

            return BigDecimal.ZERO;
        }

        return refundAmount
                .subtract(confirmedRefundAmount)
                .max(BigDecimal.ZERO);
    }


    // ==========================================
    // 29. CHECK RETRY CANDIDATE
    // ==========================================

    public boolean isRetryCandidate() {

        return isFailed()
                && !manualReviewRequired;
    }


    // ==========================================
    // 30. CHECK RECONCILIATION REQUIRED
    // ==========================================

    public boolean requiresReconciliation() {

        return isRequested()
                || isProcessing()
                || isRefundPending()
                || isFailed();
    }


    // ==========================================
    // 31. CHECK RETRY SCHEDULE
    // ==========================================

    public boolean isRetryDue(LocalDateTime now) {

        if (now == null
                || !isRetryCandidate()
                || nextRetryAt == null) {

            return false;
        }

        return !nextRetryAt.isAfter(now);
    }


    // ==========================================
    // 32. CHECK CUSTOMER REQUEST
    // ==========================================

    public boolean isCustomerRequest() {

        return requestedByType
                == CancellationRequestedBy.CUSTOMER;
    }


    // ==========================================
    // 33. CHECK ADMIN REQUEST
    // ==========================================

    public boolean isAdminRequest() {

        return requestedByType
                == CancellationRequestedBy.ADMIN;
    }


    // ==========================================
    // 34. CHECK SYSTEM REQUEST
    // ==========================================

    public boolean isSystemRequest() {

        return requestedByType
                == CancellationRequestedBy.SYSTEM;
    }


    // ==========================================
    // 35. CHECK INVENTORY RESTORATION REQUIRED
    // ==========================================

    public boolean requiresInventoryRestoration() {

        return !inventoryRestored;
    }


    // ==========================================
    // 36. CHECK REFUND INITIATION
    // ==========================================

    public boolean hasRefundInitiated() {

        return paymentRefund != null
                || refundInitiatedAt != null
                || (refundIdempotencyKey != null
                && !refundIdempotencyKey.isBlank());
    }
}