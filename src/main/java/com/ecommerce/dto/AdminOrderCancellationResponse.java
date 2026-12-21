package com.ecommerce.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;

public record AdminOrderCancellationResponse(

        // ==========================================
        // 1. CANCELLATION INFORMATION
        // ==========================================

        Long cancellationId,

        String cancellationNumber,

        OrderCancellationStatus cancellationStatus,


        // ==========================================
        // 2. ORDER INFORMATION
        // ==========================================

        Long orderId,

        String orderNumber,

        OrderStatus originalOrderStatus,

        OrderStatus currentOrderStatus,

        PaymentStatus paymentStatus,


        // ==========================================
        // 3. CUSTOMER INFORMATION
        // ==========================================

        Long customerId,

        String customerFirstName,

        String customerLastName,

        String customerEmail,


        // ==========================================
        // 4. REQUEST INFORMATION
        // ==========================================

        Long requestedById,

        CancellationRequestedBy requestedByType,

        CancellationReason cancellationReason,

        String reasonDescription,


        // ==========================================
        // 5. FINANCIAL INFORMATION
        // ==========================================

        Long paymentId,

        Long paymentRefundId,

        BigDecimal originalPaidAmount,

        BigDecimal previouslyRefundedAmount,

        BigDecimal refundAmount,

        BigDecimal confirmedRefundAmount,

        String currency,


        // ==========================================
        // 6. PROCESSING FLAGS
        // ==========================================

        boolean refundRequired,

        boolean refundConfirmed,

        boolean financiallyReconciled,

        boolean dispatchBlocked,

        boolean inventoryRestored,

        boolean shipmentCancelled,

        boolean manualReviewRequired,


        // ==========================================
        // 7. FAILURE AND RETRY INFORMATION
        // ==========================================

        String failureCode,

        String failureReason,

        int retryCount,


        // ==========================================
        // 8. LIFECYCLE TIMESTAMPS
        // ==========================================

        LocalDateTime requestedAt,

        LocalDateTime processingStartedAt,

        LocalDateTime refundInitiatedAt,

        LocalDateTime refundConfirmedAt,

        LocalDateTime completedAt,

        LocalDateTime failedAt,

        LocalDateTime lastRetryAt,

        LocalDateTime nextRetryAt,

        LocalDateTime lastReconciledAt,


        // ==========================================
        // 9. OPTIMISTIC LOCKING
        // ==========================================

        Long version

) {
}