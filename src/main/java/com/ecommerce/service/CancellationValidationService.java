package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.Shipment;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.Role;
import com.ecommerce.enums.ShipmentStatus;

import com.ecommerce.exception.DuplicateOrderCancellationException;
import com.ecommerce.exception.OrderCancellationNotAllowedException;

@Service
public class CancellationValidationService {


    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final String SUPPORTED_CURRENCY = "USD";

    private static final int MAX_DESCRIPTION_LENGTH = 1000;

    private static final int MAX_RETRY_COUNT = 5;

    private static final Set<OrderStatus>
            CANCELLABLE_ORDER_STATUSES = Set.of(

                    OrderStatus.PLACED,

                    OrderStatus.CONFIRMED,

                    OrderStatus.PROCESSING
            );

    private static final Set<ShipmentStatus>
            CANCELLABLE_SHIPMENT_STATUSES = Set.of(

                    ShipmentStatus.PENDING,

                    ShipmentStatus.PACKED,

                    ShipmentStatus.CANCELLED
            );


    // ==========================================
    // 2. VALIDATE ACTIVE REQUESTER
    // ==========================================

    public void validateActiveRequester(
            Customer requester) {

        if (requester == null
                || requester.getId() == null) {

            throw new AccessDeniedException(
                    "Authenticated requester is required"
            );
        }

        if (!requester.isActive()) {

            throw new AccessDeniedException(
                    "Requester account is inactive"
            );
        }
    }


    // ==========================================
    // 3. VALIDATE CUSTOMER REQUESTER
    // ==========================================

    public void validateCustomerRequester(
            Customer requester) {

        validateActiveRequester(requester);

        if (requester.getRole() != Role.CUSTOMER) {

            throw new AccessDeniedException(
                    "Customer access is required"
            );
        }
    }


    // ==========================================
    // 4. VALIDATE ADMIN REQUESTER
    // ==========================================

    public void validateAdminRequester(
            Customer requester) {

        validateActiveRequester(requester);

        if (requester.getRole() != Role.ADMIN) {

            throw new AccessDeniedException(
                    "Administrator access is required"
            );
        }
    }


    // ==========================================
    // 5. VALIDATE ORDER OWNERSHIP
    // ==========================================

    public void validateOrderOwnership(
            Order order,
            Customer requester) {

        validateCustomerRequester(requester);

        if (order == null
                || order.getCustomer() == null
                || !Objects.equals(
                        order.getCustomer().getId(),
                        requester.getId()
                )) {

            throw new AccessDeniedException(
                    "Order is not accessible"
            );
        }
    }


    // ==========================================
    // 6. VALIDATE REQUESTER TYPE
    // ==========================================

    public void validateRequester(
            Order order,
            Customer requester,
            CancellationRequestedBy requestedByType) {

        if (requestedByType == null) {

            throw new IllegalArgumentException(
                    "Cancellation requester type is required"
            );
        }

        switch (requestedByType) {

            case CUSTOMER -> {

                validateOrderOwnership(
                        order,
                        requester
                );
            }

            case ADMIN -> {

                validateAdminRequester(requester);
            }

            case SYSTEM -> {

                throw new AccessDeniedException(
                        "System cancellation is not enabled"
                );
            }
        }
    }


    // ==========================================
    // 7. NORMALIZE DESCRIPTION
    // ==========================================

    public String normalizeDescription(
            String description) {

        if (description == null
                || description.isBlank()) {

            return null;
        }

        String normalized = description.strip();

        if (normalized.length()
                > MAX_DESCRIPTION_LENGTH) {

            throw new IllegalArgumentException(
                    "Cancellation description cannot exceed "
                    + MAX_DESCRIPTION_LENGTH
                    + " characters"
            );
        }

        return normalized;
    }


    // ==========================================
    // 8. VALIDATE CANCELLATION REASON
    // ==========================================

    public void validateCancellationReason(
            CancellationReason cancellationReason,
            String reasonDescription,
            CancellationRequestedBy requestedByType) {

        if (cancellationReason == null) {

            throw new IllegalArgumentException(
                    "Cancellation reason is required"
            );
        }

        if (requestedByType == null) {

            throw new IllegalArgumentException(
                    "Cancellation requester type is required"
            );
        }

        String normalizedDescription =
                normalizeDescription(reasonDescription);

        if (requestedByType
                == CancellationRequestedBy.CUSTOMER
                && !cancellationReason.isCustomerSelectable()) {

            throw new IllegalArgumentException(
                    "Selected cancellation reason "
                    + "is not available to customers"
            );
        }

        if (cancellationReason.requiresDescription()
                && normalizedDescription == null) {

            throw new IllegalArgumentException(
                    "Additional cancellation description is required"
            );
        }

        if (requestedByType
                == CancellationRequestedBy.ADMIN) {

            if (normalizedDescription == null
                    || normalizedDescription.length() < 3) {

                throw new IllegalArgumentException(
                        "Administrator cancellation description "
                        + "must contain at least 3 characters"
                );
            }
        }
    }


    // ==========================================
    // 9. GET AVAILABLE CANCELLATION REASONS
    // ==========================================

    public List<CancellationReason> getAvailableReasons(
            CancellationRequestedBy requestedByType) {

        if (requestedByType
                == CancellationRequestedBy.CUSTOMER) {

            return Arrays.stream(
                            CancellationReason.values()
                    )
                    .filter(
                            CancellationReason::isCustomerSelectable
                    )
                    .toList();
        }

        if (requestedByType
                == CancellationRequestedBy.ADMIN) {

            return Arrays.asList(
                    CancellationReason.values()
            );
        }

        return List.of();
    }


    // ==========================================
    // 10. VALIDATE IDEMPOTENCY KEY
    // ==========================================

    public void validateIdempotencyKey(
            String idempotencyKey) {

        if (idempotencyKey == null
                || idempotencyKey.isBlank()) {

            throw new IllegalArgumentException(
                    "Idempotency key is required"
            );
        }

        if (idempotencyKey.length() < 16
                || idempotencyKey.length() > 100) {

            throw new IllegalArgumentException(
                    "Idempotency key must contain "
                    + "16 to 100 characters"
            );
        }

        if (!idempotencyKey.matches(
                "^[a-zA-Z0-9_-]+$")) {

            throw new IllegalArgumentException(
                    "Idempotency key contains invalid characters"
            );
        }
    }


    // ==========================================
    // 11. CHECK CANCELLABLE ORDER STATUS
    // ==========================================

    public boolean isCancellableOrderStatus(
            OrderStatus orderStatus) {

        return orderStatus != null
                && CANCELLABLE_ORDER_STATUSES.contains(
                        orderStatus
                );
    }


    // ==========================================
    // 12. VALIDATE ORDER STATUS
    // ==========================================

    public void validateOrderStatus(
            Order order) {

        if (order == null
                || order.getId() == null) {

            throw new IllegalArgumentException(
                    "Persisted order is required"
            );
        }

        if (order.getOrderStatus()
                == OrderStatus.PENDING_PAYMENT) {

            throw new OrderCancellationNotAllowedException(
                    "Pending-payment orders must use "
                    + "the existing unpaid cancellation process"
            );
        }

        if (order.getOrderStatus()
                == OrderStatus.CANCELLED) {

            throw new OrderCancellationNotAllowedException(
                    "Order has already been cancelled"
            );
        }

        if (order.getOrderStatus()
                == OrderStatus.DELIVERED) {

            throw new OrderCancellationNotAllowedException(
                    "Delivered orders cannot be cancelled"
            );
        }

        if (!isCancellableOrderStatus(
                order.getOrderStatus())) {

            throw new OrderCancellationNotAllowedException(
                    order.getId(),
                    order.getOrderStatus()
            );
        }
    }


    // ==========================================
    // 13. CHECK PAID ORDER
    // ==========================================

    public boolean isPaidOrder(
            Order order,
            Payment payment) {

        if (order == null
                || order.getId() == null
                || payment == null
                || payment.getOrder() == null) {

            return false;
        }

        if (!Objects.equals(
                order.getId(),
                payment.getOrder().getId())) {

            return false;
        }

        if (payment.getPaidAmount() == null
                || payment.getPaidAmount().signum() <= 0) {

            return false;
        }

        boolean validOrderPaymentStatus =
                order.getPaymentStatus()
                        == PaymentStatus.SUCCESS

                || order.getPaymentStatus()
                        == PaymentStatus.REFUNDED;

        boolean validPaymentStatus =
                payment.getPaymentStatus()
                        == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                        == PaymentStatus.REFUNDED;

        return validOrderPaymentStatus
                && validPaymentStatus;
    }


    // ==========================================
    // 14. VALIDATE PAID ORDER
    // ==========================================

    public void validatePaidOrder(
            Order order,
            Payment payment) {

        if (!isPaidOrder(order, payment)) {

            throw new OrderCancellationNotAllowedException(
                    "Order does not have a valid "
                    + "successful payment record"
            );
        }

        validateCurrency(order.getCurrency());

        validateCurrency(payment.getCurrency());

        if (!Objects.equals(
                order.getCurrency(),
                payment.getCurrency())) {

            throw new OrderCancellationNotAllowedException(
                    "Order and payment currencies do not match"
            );
        }

        if (order.getTotalAmount() == null
                || order.getTotalAmount().signum() <= 0) {

            throw new OrderCancellationNotAllowedException(
                    "Order total amount is invalid"
            );
        }

        if (payment.getPaidAmount().compareTo(
                order.getTotalAmount()) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Paid amount does not match the order total"
            );
        }

        validatePaymentAmounts(payment);
    }


    // ==========================================
    // 15. VALIDATE CURRENCY
    // ==========================================

    public void validateCurrency(
            String currency) {

        if (!SUPPORTED_CURRENCY.equals(currency)) {

            throw new OrderCancellationNotAllowedException(
                    "Unsupported cancellation currency"
            );
        }
    }


    // ==========================================
    // 16. VALIDATE PAYMENT AMOUNTS
    // ==========================================

    public void validatePaymentAmounts(
            Payment payment) {

        if (payment == null) {

            throw new OrderCancellationNotAllowedException(
                    "Payment record is required"
            );
        }

        BigDecimal paidAmount =
                payment.getPaidAmount();

        BigDecimal refundedAmount =
                payment.getRefundedAmount();

        if (paidAmount == null
                || refundedAmount == null) {

            throw new OrderCancellationNotAllowedException(
                    "Payment financial information is incomplete"
            );
        }

        if (paidAmount.signum() <= 0) {

            throw new OrderCancellationNotAllowedException(
                    "Paid amount must be greater than zero"
            );
        }

        if (refundedAmount.signum() < 0) {

            throw new OrderCancellationNotAllowedException(
                    "Refunded amount cannot be negative"
            );
        }

        if (refundedAmount.compareTo(paidAmount) > 0) {

            throw new OrderCancellationNotAllowedException(
                    "Refunded amount exceeds paid amount"
            );
        }

        if (payment.getPaymentStatus()
                == PaymentStatus.REFUNDED
                && refundedAmount.compareTo(
                        paidAmount) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Refunded payment has inconsistent "
                    + "financial information"
            );
        }
    }


    // ==========================================
    // 17. CHECK SHIPMENT DISPATCH STATUS
    // ==========================================

    public boolean isShipmentDispatched(
            Shipment shipment) {

        if (shipment == null) {

            return false;
        }

        return shipment.getShippedAt() != null

                || shipment.getShipmentStatus()
                        == ShipmentStatus.SHIPPED

                || shipment.getShipmentStatus()
                        == ShipmentStatus.IN_TRANSIT

                || shipment.getShipmentStatus()
                        == ShipmentStatus.OUT_FOR_DELIVERY

                || shipment.getShipmentStatus()
                        == ShipmentStatus.DELIVERED

                || shipment.getShipmentStatus()
                        == ShipmentStatus.DELIVERY_FAILED;
    }


    // ==========================================
    // 18. CHECK SHIPMENT ELIGIBILITY
    // ==========================================

    public boolean isShipmentEligible(
            Shipment shipment) {

        if (shipment == null) {

            return true;
        }

        return shipment.getShipmentStatus() != null

                && CANCELLABLE_SHIPMENT_STATUSES.contains(
                        shipment.getShipmentStatus()
                )

                && !isShipmentDispatched(shipment);
    }


    // ==========================================
    // 19. VALIDATE SHIPMENT
    // ==========================================

    public void validateShipment(
            Order order,
            Shipment shipment) {

        if (shipment == null) {

            return;
        }

        if (shipment.getOrder() == null
                || !Objects.equals(
                        shipment.getOrder().getId(),
                        order.getId()
                )) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment does not belong to the order"
            );
        }

        if (!isShipmentEligible(shipment)) {

            throw new OrderCancellationNotAllowedException(
                    order.getId(),
                    shipment.getShipmentStatus()
            );
        }
    }


    // ==========================================
    // 20. CHECK SHIPMENT CANCELLATION REQUIRED
    // ==========================================

    public boolean requiresShipmentCancellation(
            Shipment shipment) {

        return shipment != null

                && isShipmentEligible(shipment)

                && shipment.getShipmentStatus()
                        != ShipmentStatus.CANCELLED;
    }


    // ==========================================
    // 21. VALIDATE EXISTING CANCELLATION
    // ==========================================

    public void validateNoExistingCancellation(
            Order order,
            OrderCancellation existingCancellation) {

        if (existingCancellation != null) {

            throw new DuplicateOrderCancellationException(
                    order.getId()
            );
        }
    }


    // ==========================================
    // 22. VALIDATE IDEMPOTENT REQUEST
    // ==========================================

    public void validateIdempotentRequest(
            OrderCancellation existingCancellation,
            Long orderId,
            Long requesterId,
            CancellationRequestedBy requestedByType,
            CancellationReason cancellationReason,
            String reasonDescription,
            String scopedIdempotencyKey) {

        if (existingCancellation == null) {

            return;
        }

        Long existingRequesterId =
                existingCancellation.getRequestedBy() != null

                        ? existingCancellation
                                .getRequestedBy()
                                .getId()

                        : null;

        boolean sameRequest =

                Objects.equals(
                        existingCancellation.getOrder().getId(),
                        orderId
                )

                && Objects.equals(
                        existingRequesterId,
                        requesterId
                )

                && existingCancellation.getRequestedByType()
                        == requestedByType

                && existingCancellation.getCancellationReason()
                        == cancellationReason

                && Objects.equals(
                        normalizeDescription(
                                existingCancellation
                                        .getReasonDescription()
                        ),
                        normalizeDescription(reasonDescription)
                )

                && Objects.equals(
                        existingCancellation.getIdempotencyKey(),
                        scopedIdempotencyKey
                );

        if (!sameRequest) {

            throw new DuplicateOrderCancellationException(
                    "Cancellation request conflicts "
                    + "with an existing request"
            );
        }
    }


    // ==========================================
    // 23. VALIDATE PENDING REFUNDS
    // ==========================================

    public void validateNoPendingRefunds(
            BigDecimal pendingRefundAmount) {

        if (pendingRefundAmount == null
                || pendingRefundAmount.signum() < 0) {

            throw new OrderCancellationNotAllowedException(
                    "Pending refund information is invalid"
            );
        }

        if (pendingRefundAmount.signum() > 0) {

            throw new OrderCancellationNotAllowedException(
                    "An existing refund must be reconciled "
                    + "before cancellation can proceed"
            );
        }
    }


    // ==========================================
    // 24. CALCULATE REMAINING REFUND AMOUNT
    // ==========================================

    public BigDecimal calculateRemainingRefundAmount(
            Payment payment) {

        validatePaymentAmounts(payment);

        return payment.getPaidAmount()
                .subtract(
                        payment.getRefundedAmount()
                );
    }


    // ==========================================
    // 25. CHECK REFUND REQUIREMENT
    // ==========================================

    public boolean requiresRefund(
            Payment payment) {

        return calculateRemainingRefundAmount(
                payment
        ).signum() > 0;
    }


    // ==========================================
    // 26. VALIDATE NEW CANCELLATION
    // ==========================================

    public void validateNewCancellation(
            Order order,
            Payment payment,
            Shipment shipment,
            OrderCancellation existingCancellation,
            Customer requester,
            CancellationRequestedBy requestedByType,
            CancellationReason cancellationReason,
            String reasonDescription,
            String idempotencyKey,
            BigDecimal pendingRefundAmount) {

        validateRequester(
                order,
                requester,
                requestedByType
        );

        validateCancellationReason(
                cancellationReason,
                reasonDescription,
                requestedByType
        );

        validateIdempotencyKey(
                idempotencyKey
        );

        validateNoExistingCancellation(
                order,
                existingCancellation
        );

        validateOrderStatus(order);

        validatePaidOrder(
                order,
                payment
        );

        validateShipment(
                order,
                shipment
        );

        validateNoPendingRefunds(
                pendingRefundAmount
        );
    }


    // ==========================================
    // 27. VALIDATE CANCELLATION VERSION
    // ==========================================

    public void validateVersion(
            OrderCancellation cancellation,
            Long requestedVersion) {

        if (cancellation == null) {

            throw new IllegalArgumentException(
                    "Cancellation record is required"
            );
        }

        if (requestedVersion == null
                || requestedVersion < 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation version is required"
            );
        }

        if (!Objects.equals(
                cancellation.getVersion(),
                requestedVersion
        )) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation record has been modified. "
                    + "Refresh the record before retrying."
            );
        }
    }


    // ==========================================
    // 28. VALIDATE RETRY REASON
    // ==========================================

    public void validateRetryReason(
            String retryReason) {

        String normalizedReason =
                normalizeDescription(retryReason);

        if (normalizedReason == null
                || normalizedReason.length() < 3) {

            throw new IllegalArgumentException(
                    "Retry reason must contain "
                    + "at least 3 characters"
            );
        }
    }


    // ==========================================
    // 29. CHECK RETRY CANDIDATE
    // ==========================================

    public boolean isRetryCandidate(
            OrderCancellation cancellation) {

        return cancellation != null

                && cancellation.getCancellationStatus()
                        == OrderCancellationStatus.FAILED

                && cancellation.isDispatchBlocked()

                && !cancellation.isManualReviewRequired()

                && cancellation.getRetryCount()
                        < MAX_RETRY_COUNT;
    }


    // ==========================================
    // 30. VALIDATE RETRY REQUEST
    // ==========================================

    public void validateRetryRequest(
            OrderCancellation cancellation,
            Customer requester,
            Long requestedVersion,
            String retryReason) {

        validateAdminRequester(requester);

        validateVersion(
                cancellation,
                requestedVersion
        );

        validateRetryReason(retryReason);

        if (!isRetryCandidate(cancellation)) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation is not eligible for retry"
            );
        }

        validateOrderStatus(
                cancellation.getOrder()
        );
    }


    // ==========================================
    // 31. VALIDATE STATUS TRANSITION
    // ==========================================

    public void validateStatusTransition(
            OrderCancellationStatus currentStatus,
            OrderCancellationStatus newStatus) {

        if (currentStatus == null
                || newStatus == null) {

            throw new IllegalArgumentException(
                    "Cancellation statuses are required"
            );
        }

        if (currentStatus == newStatus) {

            return;
        }

        boolean validTransition = switch (currentStatus) {

            case REQUESTED ->

                    newStatus
                            == OrderCancellationStatus.PROCESSING

                    || newStatus
                            == OrderCancellationStatus.REJECTED;

            case PROCESSING ->

                    newStatus
                            == OrderCancellationStatus.REFUND_PENDING

                    || newStatus
                            == OrderCancellationStatus.COMPLETED

                    || newStatus
                            == OrderCancellationStatus.FAILED;

            case REFUND_PENDING ->

            newStatus
                    == OrderCancellationStatus.PROCESSING

            || newStatus
                    == OrderCancellationStatus.COMPLETED

            || newStatus
                    == OrderCancellationStatus.FAILED;

            case FAILED ->

                    newStatus
                            == OrderCancellationStatus.PROCESSING;

            case COMPLETED, REJECTED -> false;
        };

        if (!validTransition) {

            throw new OrderCancellationNotAllowedException(
                    "Invalid cancellation status transition: "
                    + currentStatus
                    + " -> "
                    + newStatus
            );
        }
    }


    // ==========================================
    // 32. VALIDATE DISPATCH PROTECTION
    // ==========================================

    public void validateDispatchAllowed(
            OrderCancellation cancellation) {

        if (cancellation != null
                && cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Order shipment is blocked "
                    + "by a cancellation operation"
            );
        }
    }


    // ==========================================
    // 33. VALIDATE REFUND PROTECTION
    // ==========================================

    public void validateIndependentRefundAllowed(
            OrderCancellation cancellation) {

        if (cancellation != null
                && cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Independent refunds are blocked "
                    + "by a cancellation operation"
            );
        }
    }


    // ==========================================
    // 34. VALIDATE FINANCIAL RECONCILIATION
    // ==========================================

    public void validateFinancialReconciliation(
            OrderCancellation cancellation,
            Payment payment,
            BigDecimal verifiedSuccessfulRefundAmount,
            BigDecimal pendingRefundAmount) {

        if (cancellation == null
                || cancellation.getOrder() == null
                || cancellation.getPayment() == null) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation financial record is incomplete"
            );
        }

        validatePaidOrder(
                cancellation.getOrder(),
                payment
        );

        if (!Objects.equals(
                cancellation.getPayment().getId(),
                payment.getId())) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation payment does not match"
            );
        }

        validateNoPendingRefunds(
                pendingRefundAmount
        );

        if (verifiedSuccessfulRefundAmount == null
                || verifiedSuccessfulRefundAmount.signum() < 0) {

            throw new OrderCancellationNotAllowedException(
                    "Verified refund amount is invalid"
            );
        }

        if (payment.getPaidAmount().compareTo(
                cancellation.getOriginalPaidAmount()) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Original payment amount has changed"
            );
        }

        if (verifiedSuccessfulRefundAmount.compareTo(
                payment.getPaidAmount()) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Full payment refund has not been verified"
            );
        }

        if (payment.getRefundedAmount().compareTo(
                verifiedSuccessfulRefundAmount) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Payment refund records are not reconciled"
            );
        }

        if (payment.getPaymentStatus()
                != PaymentStatus.REFUNDED) {

            throw new OrderCancellationNotAllowedException(
                    "Payment has not been marked fully refunded"
            );
        }

        if (!cancellation.isFinanciallyReconciled()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation refund confirmation is incomplete"
            );
        }
    }


    // ==========================================
    // 35. VALIDATE CANCELLATION COMPLETION
    // ==========================================

    public void validateCancellationCompletion(
            OrderCancellation cancellation,
            Payment payment,
            Shipment shipment,
            BigDecimal verifiedSuccessfulRefundAmount,
            BigDecimal pendingRefundAmount) {

        if (cancellation == null) {

            throw new IllegalArgumentException(
                    "Cancellation record is required"
            );
        }

        validateStatusTransition(
                cancellation.getCancellationStatus(),
                OrderCancellationStatus.COMPLETED
        );

        validateOrderStatus(
                cancellation.getOrder()
        );

        validateFinancialReconciliation(
                cancellation,
                payment,
                verifiedSuccessfulRefundAmount,
                pendingRefundAmount
        );

        validateShipment(
                cancellation.getOrder(),
                shipment
        );

        if (!cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation dispatch protection is missing"
            );
        }
    }


    // ==========================================
    // 36. CHECK DELIVERED ORDER
    // ==========================================

    public boolean isReturnRequired(
            Order order) {

        return order != null

                && order.getOrderStatus()
                        == OrderStatus.DELIVERED;
    }


    // ==========================================
    // 37. GET MAXIMUM RETRY COUNT
    // ==========================================

    public int getMaxRetryCount() {

        return MAX_RETRY_COUNT;
    }

}