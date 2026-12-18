package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.RefundStatus;
import com.ecommerce.enums.ShipmentStatus;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderCancellationResponse {


    // ==========================================
    // 1. CANCELLATION IDENTIFICATION
    // ==========================================

    private Long id;

    private String cancellationNumber;


    // ==========================================
    // 2. ORDER INFORMATION
    // ==========================================

    private Long orderId;

    private String orderNumber;

    private OrderStatus originalOrderStatus;

    private OrderStatus currentOrderStatus;

    private PaymentStatus paymentStatus;


    // ==========================================
    // 3. CUSTOMER INFORMATION
    // ==========================================

    private Long customerId;

    private String customerFirstName;

    private String customerLastName;

    private String customerEmail;


    // ==========================================
    // 4. REQUESTER INFORMATION
    // ==========================================

    private Long requestedById;

    private String requestedByName;

    private String requestedByEmail;

    private CancellationRequestedBy requestedByType;


    // ==========================================
    // 5. CANCELLATION REASON
    // ==========================================

    private CancellationReason cancellationReason;

    private String cancellationReasonDisplayName;

    private String reasonDescription;


    // ==========================================
    // 6. CANCELLATION STATUS
    // ==========================================

    private OrderCancellationStatus cancellationStatus;

    private String statusMessage;


    // ==========================================
    // 7. PAYMENT INFORMATION
    // ==========================================

    private Long paymentId;

    private String paymentNumber;

    private Long paymentRefundId;

    private String refundNumber;

    private RefundStatus refundStatus;


    // ==========================================
    // 8. FINANCIAL INFORMATION
    // ==========================================

    private BigDecimal originalPaidAmount =
            BigDecimal.ZERO;

    private BigDecimal previouslyRefundedAmount =
            BigDecimal.ZERO;

    private BigDecimal refundAmount =
            BigDecimal.ZERO;

    private BigDecimal confirmedRefundAmount =
            BigDecimal.ZERO;

    private BigDecimal remainingRefundAmount =
            BigDecimal.ZERO;

    private String currency = "USD";

    private boolean refundRequired;

    private boolean refundConfirmed;

    private boolean financiallyReconciled;


    // ==========================================
    // 9. SHIPMENT INFORMATION
    // ==========================================

    private Long shipmentId;

    private String shipmentNumber;

    private ShipmentStatus shipmentStatus;

    private boolean shipmentExists;

    private boolean shipmentCancelled;

    private boolean dispatchBlocked;

    private LocalDateTime shipmentCancelledAt;


    // ==========================================
    // 10. INVENTORY RESTORATION
    // ==========================================

    private boolean inventoryRestored;

    private boolean inventoryRestorationRequired;

    private LocalDateTime inventoryRestoredAt;


    // ==========================================
    // 11. FAILURE INFORMATION
    // ==========================================

    private String failureCode;

    private String failureReason;

    private String rejectionReason;

    private boolean manualReviewRequired;


    // ==========================================
    // 12. RETRY AND RECONCILIATION
    // ==========================================

    private int retryCount;

    private boolean retryAllowed;

    private boolean reconciliationRequired;

    private LocalDateTime lastRetryAt;

    private LocalDateTime nextRetryAt;

    private LocalDateTime lastReconciledAt;


    // ==========================================
    // 13. CANCELLATION STATE FLAGS
    // ==========================================

    private boolean requested;

    private boolean processing;

    private boolean refundPending;

    private boolean completed;

    private boolean failed;

    private boolean rejected;

    private boolean inProgress;

    private boolean terminal;


    // ==========================================
    // 14. PROCESSING TIMESTAMPS
    // ==========================================

    private LocalDateTime requestedAt;

    private LocalDateTime processingStartedAt;

    private LocalDateTime refundInitiatedAt;

    private LocalDateTime refundConfirmedAt;

    private LocalDateTime completedAt;

    private LocalDateTime failedAt;

    private LocalDateTime rejectedAt;


    // ==========================================
    // 15. AUDIT TIMESTAMPS
    // ==========================================

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;


    // ==========================================
    // 16. OPTIMISTIC LOCKING VERSION
    // ==========================================

    private Long version;

}