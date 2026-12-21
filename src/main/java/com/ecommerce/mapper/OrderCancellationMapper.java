package com.ecommerce.mapper;

import org.springframework.stereotype.Component;

import com.ecommerce.dto.CustomerOrderCancellationResponse;
import com.ecommerce.dto.AdminOrderCancellationResponse;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;

import com.ecommerce.enums.OrderCancellationStatus;

@Component
public class OrderCancellationMapper {

    // ==========================================
    // 1. VALIDATE CANCELLATION
    // ==========================================

    private void validateCancellation(
            OrderCancellation cancellation) {

        if (cancellation == null) {

            throw new IllegalArgumentException(
                    "Cancellation record is required"
            );
        }

        if (cancellation.getOrder() == null) {

            throw new IllegalStateException(
                    "Cancellation order is missing"
            );
        }

        if (cancellation.getCancellationStatus() == null) {

            throw new IllegalStateException(
                    "Cancellation status is missing"
            );
        }
    }


    // ==========================================
    // 2. BUILD CUSTOMER STATUS MESSAGE
    // ==========================================

    private String buildCustomerMessage(
            OrderCancellation cancellation) {

        OrderCancellationStatus status =
                cancellation.getCancellationStatus();

        return switch (status) {

            case REQUESTED ->

                    "Your order cancellation request has been received.";

            case PROCESSING ->

                    cancellation.isFinanciallyReconciled()

                            ? "Your refund has been reconciled. "
                                    + "Your cancellation is being finalized."

                            : "Your order cancellation is being processed.";

            case REFUND_PENDING ->

                    "Your refund is awaiting confirmation.";

            case COMPLETED ->

                    "Your order cancellation has been completed.";

            case FAILED ->

                    cancellation.isFinanciallyReconciled()

                            ? "Your refund has been reconciled, "
                                    + "but cancellation completion requires "
                                    + "further assistance."

                            : "Your cancellation could not be completed "
                                    + "automatically. Please contact support "
                                    + "if the issue persists.";

            case REJECTED ->

                    "Your order cancellation request was not approved.";

            default ->

                    "Your cancellation status is being updated.";
        };
    }


    // ==========================================
    // 3. MAP CUSTOMER CANCELLATION RESPONSE
    // ==========================================

    public CustomerOrderCancellationResponse toCustomerResponse(
            OrderCancellation cancellation) {

        validateCancellation(cancellation);

        Order order =
                cancellation.getOrder();

        return new CustomerOrderCancellationResponse(

                cancellation.getId(),

                cancellation.getCancellationNumber(),

                order.getId(),

                order.getOrderNumber(),

                cancellation.getCancellationStatus(),

                cancellation.getOriginalPaidAmount(),

                cancellation.getPreviouslyRefundedAmount(),

                cancellation.getRefundAmount(),

                cancellation.getConfirmedRefundAmount(),

                cancellation.getCurrency(),

                cancellation.isRefundRequired(),

                cancellation.isRefundConfirmed(),

                cancellation.isFinanciallyReconciled(),

                cancellation.getRequestedAt(),

                cancellation.getRefundConfirmedAt(),

                cancellation.getCompletedAt(),

                buildCustomerMessage(cancellation)

        );
    }


    // ==========================================
    // 4. MAP ADMIN CANCELLATION RESPONSE
    // ==========================================

    public AdminOrderCancellationResponse toAdminResponse(
            OrderCancellation cancellation) {

        validateCancellation(cancellation);

        Order order =
                cancellation.getOrder();

        if (order.getCustomer() == null) {

            throw new IllegalStateException(
                    "Cancellation customer is missing"
            );
        }

        Long requestedById =
                cancellation.getRequestedBy() != null

                        ? cancellation.getRequestedBy().getId()

                        : null;

        Long paymentId =
                cancellation.getPayment() != null

                        ? cancellation.getPayment().getId()

                        : null;

        Long paymentRefundId =
                cancellation.getPaymentRefund() != null

                        ? cancellation.getPaymentRefund().getId()

                        : null;

        return new AdminOrderCancellationResponse(

                // ==================================
                // 1. CANCELLATION INFORMATION
                // ==================================

                cancellation.getId(),

                cancellation.getCancellationNumber(),

                cancellation.getCancellationStatus(),


                // ==================================
                // 2. ORDER INFORMATION
                // ==================================

                order.getId(),

                order.getOrderNumber(),

                cancellation.getOriginalOrderStatus(),

                order.getOrderStatus(),

                order.getPaymentStatus(),


                // ==================================
                // 3. CUSTOMER INFORMATION
                // ==================================

                order.getCustomer().getId(),

                order.getCustomerFirstName(),

                order.getCustomerLastName(),

                order.getCustomerEmail(),


                // ==================================
                // 4. REQUEST INFORMATION
                // ==================================

                requestedById,

                cancellation.getRequestedByType(),

                cancellation.getCancellationReason(),

                cancellation.getReasonDescription(),


                // ==================================
                // 5. FINANCIAL INFORMATION
                // ==================================

                paymentId,

                paymentRefundId,

                cancellation.getOriginalPaidAmount(),

                cancellation.getPreviouslyRefundedAmount(),

                cancellation.getRefundAmount(),

                cancellation.getConfirmedRefundAmount(),

                cancellation.getCurrency(),


                // ==================================
                // 6. PROCESSING FLAGS
                // ==================================

                cancellation.isRefundRequired(),

                cancellation.isRefundConfirmed(),

                cancellation.isFinanciallyReconciled(),

                cancellation.isDispatchBlocked(),

                cancellation.isInventoryRestored(),

                cancellation.isShipmentCancelled(),

                cancellation.isManualReviewRequired(),


                // ==================================
                // 7. FAILURE AND RETRY INFORMATION
                // ==================================

                cancellation.getFailureCode(),

                cancellation.getFailureReason(),

                cancellation.getRetryCount(),


                // ==================================
                // 8. LIFECYCLE TIMESTAMPS
                // ==================================

                cancellation.getRequestedAt(),

                cancellation.getProcessingStartedAt(),

                cancellation.getRefundInitiatedAt(),

                cancellation.getRefundConfirmedAt(),

                cancellation.getCompletedAt(),

                cancellation.getFailedAt(),

                cancellation.getLastRetryAt(),

                cancellation.getNextRetryAt(),

                cancellation.getLastReconciledAt(),


                // ==================================
                // 9. OPTIMISTIC LOCKING VERSION
                // ==================================

                cancellation.getVersion()

        );
    }
}