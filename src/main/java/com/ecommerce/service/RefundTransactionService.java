package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.RefundPreparation;
import com.ecommerce.dto.RefundRequest;
import com.ecommerce.dto.PaymentRefundResponse;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentRefund;
import com.ecommerce.entity.PaymentTransaction;

import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentTransactionStatus;
import com.ecommerce.enums.RefundStatus;
import com.ecommerce.enums.OrderCancellationStatus;

import com.ecommerce.exception.IdempotencyConflictException;
import com.ecommerce.exception.InvalidPaymentStatusException;
import com.ecommerce.exception.InvalidRefundAmountException;
import com.ecommerce.exception.OrderNotFoundException;
import com.ecommerce.exception.PaymentNotFoundException;
import com.ecommerce.exception.PaymentProcessingException;
import com.ecommerce.exception.PaymentTransactionNotFoundException;
import com.ecommerce.exception.PaymentRefundNotFoundException;
import com.ecommerce.exception.OrderCancellationNotFoundException;
import com.ecommerce.exception.OrderCancellationNotAllowedException;

import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.PaymentRepository;
import com.ecommerce.repository.PaymentRefundRepository;
import com.ecommerce.repository.PaymentTransactionRepository;
import com.ecommerce.repository.OrderCancellationRepository;
import com.ecommerce.repository.ShipmentRepository;

import com.ecommerce.event.PaymentNotificationPublisher;

import com.stripe.model.Refund;

@Service
public class RefundTransactionService {

    private final OrderRepository orderRepository;

    private final PaymentRepository paymentRepository;

    private final PaymentTransactionRepository
            paymentTransactionRepository;

    private final PaymentRefundRepository
            paymentRefundRepository;

    private final PaymentNotificationPublisher
            paymentNotificationPublisher;

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final CancellationValidationService
            cancellationValidationService;

    private final ShipmentRepository shipmentRepository;

    private static final Set<RefundStatus>
            COMMITTED_REFUND_STATUSES = Set.of(
                    RefundStatus.INITIATED,
                    RefundStatus.PENDING,
                    RefundStatus.SUCCESS
            );


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public RefundTransactionService(
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            PaymentRefundRepository paymentRefundRepository,
            PaymentNotificationPublisher paymentNotificationPublisher,
            OrderCancellationRepository orderCancellationRepository,
            CancellationValidationService cancellationValidationService,
            ShipmentRepository shipmentRepository) {

        this.orderRepository = orderRepository;

        this.paymentRepository = paymentRepository;

        this.paymentTransactionRepository =
                paymentTransactionRepository;

        this.paymentRefundRepository =
                paymentRefundRepository;

        this.paymentNotificationPublisher =
                paymentNotificationPublisher;

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.cancellationValidationService =
                cancellationValidationService;

        this.shipmentRepository = shipmentRepository;
    }


    // ==========================================
    // 2. GENERATE REFUND NUMBER
    // ==========================================

    private String generateRefundNumber() {

        return "REF-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
    }


    // ==========================================
    // 3. GENERATE SCOPED IDEMPOTENCY KEY
    // ==========================================

    private String generateRefundIdempotencyKey(
            Long paymentId,
            String requestKey) {

        String value = paymentId + ":" + requestKey;

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8)
            );

            return "refund-" + HexFormat.of()
                    .formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "Unable to generate refund idempotency key",
                    exception
            );
        }
    }


    // ==========================================
    // 4. VALIDATE REFUND REQUEST
    // ==========================================

    private void validateRefundRequest(
            RefundRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Refund request is required"
            );
        }

        if (request.getAmount() == null
                || request.getAmount().compareTo(
                        new BigDecimal("0.01")) < 0) {

            throw new InvalidRefundAmountException(
                    "Refund amount must be at least 0.01"
            );
        }

        try {

            request.getAmount().setScale(
                    2,
                    RoundingMode.UNNECESSARY
            );

        } catch (ArithmeticException exception) {

            throw new InvalidRefundAmountException(
                    "Refund amount cannot exceed two decimal places"
            );
        }

        if (request.getRefundReason() == null
                || request.getRefundReason().isBlank()
                || request.getRefundReason().length() > 500) {

            throw new IllegalArgumentException(
                    "Valid refund reason is required"
            );
        }

        String key = request.getIdempotencyKey();

        if (key == null
                || key.isBlank()
                || key.length() < 16
                || key.length() > 100
                || !key.equals(key.trim())) {

            throw new IllegalArgumentException(
                    "Valid idempotency key is required"
            );
        }
    }


    // ==========================================
    // 5. FIND PAYMENT
    // ==========================================

    private Payment findPaymentOrThrow(Long paymentId) {

        return paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found"
                        )
                );
    }


    // ==========================================
    // 6. LOCK ORDER
    // ==========================================

    private Order findOrderForUpdate(Long orderId) {

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );
    }


    // ==========================================
    // 7. LOCK PAYMENT
    // ==========================================

    private Payment findPaymentForUpdate(Long paymentId) {

        return paymentRepository
                .findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found"
                        )
                );
    }


    // ==========================================
    // 8. VALIDATE PAYMENT ELIGIBILITY
    // ==========================================

    private void validatePaymentForRefund(
            Payment payment) {

        if (payment.getPaymentStatus()
                != PaymentStatus.SUCCESS) {

            throw new InvalidPaymentStatusException(
                    "Only successful payments can be refunded"
            );
        }

        if (payment.getPaidAmount() == null
                || payment.getPaidAmount()
                        .compareTo(BigDecimal.ZERO) <= 0) {

            throw new InvalidPaymentStatusException(
                    "Payment does not contain a refundable amount"
            );
        }
    }


    // ==========================================
    // 9. FIND SUCCESSFUL TRANSACTION
    // ==========================================

    private PaymentTransaction findSuccessfulTransaction(
            Payment payment) {

        var transactions =
                paymentTransactionRepository
                        .findByPaymentIdForUpdate(
                                payment.getId()
                        )
                        .stream()
                        .filter(transaction ->
                                transaction.getTransactionStatus()
                                == PaymentTransactionStatus.SUCCESS
                        )
                        .toList();

        if (transactions.isEmpty()) {

            throw new PaymentTransactionNotFoundException(
                    "Successful payment transaction not found"
            );
        }

        if (transactions.size() != 1) {

            throw new PaymentProcessingException(
                    "Multiple successful transactions require reconciliation"
            );
        }

        PaymentTransaction transaction =
                transactions.get(0);

        if (transaction.getGatewayPaymentIntentId() == null
                || transaction.getGatewayPaymentIntentId()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier is missing"
            );
        }

        return transaction;
    }


    // ==========================================
    // 10. CALCULATE REFUNDABLE AMOUNT
    // ==========================================

    private BigDecimal calculateRefundableAmount(
            Payment payment) {

        BigDecimal committedAmount =
                paymentRefundRepository
                        .sumRefundAmountByPaymentIdAndStatuses(
                                payment.getId(),
                                COMMITTED_REFUND_STATUSES
                        );

        if (committedAmount == null) {

            committedAmount = BigDecimal.ZERO;
        }

        BigDecimal refundableAmount =
                payment.getPaidAmount()
                        .subtract(committedAmount);

        if (refundableAmount.compareTo(
                BigDecimal.ZERO) < 0) {

            throw new PaymentProcessingException(
                    "Inconsistent refund balance"
            );
        }

        return refundableAmount;
    }


    // ==========================================
    // 11. VALIDATE REFUND AMOUNT
    // ==========================================

    private void validateRefundAmount(
            Payment payment,
            PaymentTransaction transaction,
            BigDecimal requestedAmount) {

        BigDecimal refundableAmount =
                calculateRefundableAmount(payment);

        if (requestedAmount.compareTo(
                refundableAmount) > 0) {

            throw new InvalidRefundAmountException(
                    "Requested refund exceeds refundable amount"
            );
        }

        BigDecimal transactionRefunds =
                paymentRefundRepository
                        .sumRefundAmountByTransactionIdAndStatuses(
                                transaction.getId(),
                                COMMITTED_REFUND_STATUSES
                        );

        if (transactionRefunds == null) {

            transactionRefunds = BigDecimal.ZERO;
        }

        BigDecimal transactionRemaining =
                transaction.getAmount()
                        .subtract(transactionRefunds);

        if (requestedAmount.compareTo(
                transactionRemaining) > 0) {

            throw new InvalidRefundAmountException(
                    "Refund exceeds transaction balance"
            );
        }
    }


    // ==========================================
    // 12. VALIDATE EXISTING REFUND
    // ==========================================

    private void validateExistingRefund(
            PaymentRefund refund,
            Long paymentId,
            RefundRequest request) {

        if (!Objects.equals(
                refund.getPayment().getId(),
                paymentId)

                || refund.getAmount().compareTo(
                        request.getAmount()) != 0

                || !refund.getRefundReason().equals(
                        request.getRefundReason().trim())) {

            throw new IdempotencyConflictException(
                    "Idempotency key already used with different refund details"
            );
        }
    }


    // ==========================================
    // 13. CREATE REFUND RECORD
    // ==========================================

    private PaymentRefund createRefund(
            Payment payment,
            PaymentTransaction transaction,
            RefundRequest request,
            String requestedBy,
            String idempotencyKey) {

        PaymentRefund refund = new PaymentRefund();

        refund.setRefundNumber(
                generateRefundNumber()
        );

        refund.setPayment(payment);

        refund.setPaymentTransaction(transaction);

        refund.setIdempotencyKey(idempotencyKey);

        refund.setAmount(
                request.getAmount().setScale(
                        2,
                        RoundingMode.UNNECESSARY
                )
        );

        refund.setCurrency(payment.getCurrency());

        refund.setRefundStatus(
                RefundStatus.INITIATED
        );

        refund.setRefundReason(
                request.getRefundReason().trim()
        );

        refund.setRequestedBy(requestedBy);

        return paymentRefundRepository
                .saveAndFlush(refund);
    }


    // ==========================================
    // 14. MAP REFUND PREPARATION
    // ==========================================

    private RefundPreparation mapToPreparation(
            PaymentRefund refund) {

        Payment payment = refund.getPayment();

        PaymentTransaction transaction =
                refund.getPaymentTransaction();

        return new RefundPreparation(
                payment.getOrder().getId(),
                payment.getId(),
                transaction.getId(),
                refund.getId(),
                refund.getRefundNumber(),
                transaction.getGatewayPaymentIntentId(),
                refund.getGatewayRefundId(),
                refund.getIdempotencyKey(),
                refund.getAmount(),
                refund.getCurrency(),
                refund.getCreatedAt()
        );
    }


    // ==========================================
    // 15. PREPARE ADMIN REFUND
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public RefundPreparation prepareRefund(
            Long paymentId,
            RefundRequest request,
            String requestedBy) {

        if (paymentId == null || paymentId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid payment ID"
            );
        }

        if (requestedBy == null
                || requestedBy.isBlank()
                || requestedBy.length() > 255) {

            throw new IllegalArgumentException(
                    "Valid administrator identity is required"
            );
        }

        validateRefundRequest(request);

        // 1. Identify the parent order

        Payment existingPayment =
                findPaymentOrThrow(paymentId);

        Long orderId =
                existingPayment.getOrder().getId();

        // 2. Lock the order first

        findOrderForUpdate(orderId);

        // 3. Prevent conflicting cancellation refunds

        validateIndependentRefundAllowed(orderId);

        // 4. Lock payment

        Payment payment =
                findPaymentForUpdate(paymentId);

        // 5. Generate payment-scoped idempotency key

        String idempotencyKey =
                generateRefundIdempotencyKey(
                        paymentId,
                        request.getIdempotencyKey()
                );

        // 6. Check existing refund

        var existingRefund =
                paymentRefundRepository
                        .findByIdempotencyKey(
                                idempotencyKey
                        );

        if (existingRefund.isPresent()) {

            PaymentRefund refund =
                    existingRefund.get();

            validateExistingRefund(
                    refund,
                    paymentId,
                    request
            );

            return mapToPreparation(refund);
        }

        // 7. Validate payment eligibility

        validatePaymentForRefund(payment);

        // 8. Lock successful transaction

        PaymentTransaction transaction =
                findSuccessfulTransaction(payment);

        // 9. Validate refundable balance

        validateRefundAmount(
                payment,
                transaction,
                request.getAmount()
        );

        // 10. Persist refund before calling Stripe

        PaymentRefund refund = createRefund(
                payment,
                transaction,
                request,
                requestedBy,
                idempotencyKey
        );

        // 11. Publish refund initiated notification

        paymentNotificationPublisher
                .publishRefundInitiated(refund);

        // 12. Return refund preparation

        return mapToPreparation(refund);
    }


    // ==========================================
    // 16. MAP STRIPE REFUND STATUS
    // ==========================================

    private RefundStatus mapStripeRefundStatus(
            String gatewayStatus) {

        if (gatewayStatus == null) {

            throw new PaymentProcessingException(
                    "Gateway refund status is missing"
            );
        }

        return switch (gatewayStatus) {

            case "pending", "requires_action" ->
                    RefundStatus.PENDING;

            case "succeeded" ->
                    RefundStatus.SUCCESS;

            case "failed" ->
                    RefundStatus.FAILED;

            case "canceled" ->
                    RefundStatus.CANCELLED;

            default -> throw new PaymentProcessingException(
                    "Unsupported gateway refund status"
            );
        };
    }


    // ==========================================
    // 17. VALIDATE GATEWAY REFUND ASSOCIATION
    // ==========================================

    private void validateGatewayRefundAssociation(
            Order order,
            Payment payment,
            PaymentTransaction transaction,
            PaymentRefund refund,
            Refund gatewayRefund) {

        if (gatewayRefund == null
                || gatewayRefund.getId() == null) {

            throw new PaymentProcessingException(
                    "Invalid gateway refund response"
            );
        }

        // 1. Validate internal associations

        if (!Objects.equals(
                payment.getOrder().getId(),
                order.getId())

                || !Objects.equals(
                        transaction.getPayment().getId(),
                        payment.getId())

                || !Objects.equals(
                        refund.getPayment().getId(),
                        payment.getId())

                || !Objects.equals(
                        refund.getPaymentTransaction().getId(),
                        transaction.getId())) {

            throw new PaymentProcessingException(
                    "Invalid refund record association"
            );
        }

        // 2. Validate gateway refund identifier

        if (refund.getGatewayRefundId() != null
                && !refund.getGatewayRefundId()
                        .equals(gatewayRefund.getId())) {

            throw new PaymentProcessingException(
                    "Gateway refund identifier mismatch"
            );
        }

        // 3. Validate PaymentIntent identifier

        if (transaction.getGatewayPaymentIntentId() == null
                || !transaction.getGatewayPaymentIntentId()
                        .equals(gatewayRefund.getPaymentIntent())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }

        // 4. Validate amount

        long expectedAmount = refund.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (gatewayRefund.getAmount() == null
                || gatewayRefund.getAmount().longValue()
                        != expectedAmount) {

            throw new PaymentProcessingException(
                    "Gateway refund amount mismatch"
            );
        }

        // 5. Validate currency

        if (!refund.getCurrency().equalsIgnoreCase(
                gatewayRefund.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway refund currency mismatch"
            );
        }

        // 6. Validate metadata

        Map<String, String> metadata =
                gatewayRefund.getMetadata();

        if (metadata == null

                || !order.getId().toString().equals(
                        metadata.get("orderId"))

                || !payment.getId().toString().equals(
                        metadata.get("paymentId"))

                || !transaction.getId().toString().equals(
                        metadata.get("transactionId"))

                || !refund.getId().toString().equals(
                        metadata.get("refundId"))

                || !refund.getRefundNumber().equals(
                        metadata.get("refundNumber"))) {

            throw new PaymentProcessingException(
                    "Gateway refund metadata mismatch"
            );
        }
    }


    // ==========================================
    // 18. UPDATE REFUND STATUS
    // ==========================================

    private void updateRefundStatus(
            PaymentRefund refund,
            Refund gatewayRefund) {

        RefundStatus newStatus =
                mapStripeRefundStatus(
                        gatewayRefund.getStatus()
                );

        RefundStatus currentStatus =
                refund.getRefundStatus();

        // Prevent stale responses from overwriting
        // terminal refund statuses

        if (currentStatus == RefundStatus.SUCCESS
                || currentStatus == RefundStatus.FAILED
                || currentStatus == RefundStatus.CANCELLED) {

            if (currentStatus != newStatus) {

                throw new PaymentProcessingException(
                        "Conflicting refund status requires reconciliation"
                );
            }

            return;
        }

        LocalDateTime currentTime =
                LocalDateTime.now();

        refund.setGatewayRefundId(
                gatewayRefund.getId()
        );

        refund.setGatewayStatus(
                gatewayRefund.getStatus()
        );

        refund.setRefundStatus(newStatus);

        refund.setProcessedAt(currentTime);

        switch (newStatus) {

            case SUCCESS:

                refund.setRefundedAt(currentTime);

                refund.setFailureCode(null);

                refund.setFailureReason(null);

                break;

            case FAILED:

                refund.setFailedAt(currentTime);

                refund.setFailureCode("REFUND_FAILED");

                refund.setFailureReason(
                        "Gateway refund failed"
                );

                break;

            case CANCELLED:

                refund.setCancelledAt(currentTime);

                refund.setFailureReason(
                        "Gateway refund was cancelled"
                );

                break;

            case PENDING:

                refund.setFailureCode(null);

                refund.setFailureReason(null);

                break;

            default:

                throw new PaymentProcessingException(
                        "Invalid refund status transition"
                );
        }
    }


    // ==========================================
    // 19. RECONCILE PAYMENT REFUND BALANCE
    // ==========================================

    private void reconcilePaymentRefundBalance(
            Order order,
            Payment payment) {

        // 1. Calculate all successful refunds

        BigDecimal totalRefunded =
                paymentRefundRepository
                        .sumRefundAmountByPaymentIdAndStatuses(
                                payment.getId(),
                                Set.of(RefundStatus.SUCCESS)
                        );

        if (totalRefunded == null) {

            totalRefunded = BigDecimal.ZERO;
        }

        // 2. Validate refund balance

        if (totalRefunded.compareTo(
                BigDecimal.ZERO) < 0

                || totalRefunded.compareTo(
                        payment.getPaidAmount()) > 0) {

            throw new PaymentProcessingException(
                    "Invalid payment refund balance"
            );
        }

        // 3. Update refunded amount

        payment.setRefundedAmount(totalRefunded);

        // 4. Full refund

        if (totalRefunded.compareTo(
                payment.getPaidAmount()) == 0

                && payment.getPaidAmount().compareTo(
                        BigDecimal.ZERO) > 0) {

            payment.setPaymentStatus(
                    PaymentStatus.REFUNDED
            );

            if (payment.getRefundedAt() == null) {

                payment.setRefundedAt(
                        LocalDateTime.now()
                );
            }

            order.setPaymentStatus(
                    PaymentStatus.REFUNDED
            );

        } else {

            // 5. Partial refund

            payment.setPaymentStatus(
                    PaymentStatus.SUCCESS
            );

            order.setPaymentStatus(
                    PaymentStatus.SUCCESS
            );
        }

        // 6. Persist payment and order

        paymentRepository.saveAndFlush(payment);

        orderRepository.saveAndFlush(order);
    }


    // ==========================================
    // 20. PUBLISH REFUND STATUS NOTIFICATION
    // ==========================================

    private void publishRefundStatusNotification(
            PaymentRefund refund,
            RefundStatus previousStatus) {

        RefundStatus currentStatus =
                refund.getRefundStatus();

        // Prevent duplicate notifications

        if (previousStatus == currentStatus) {

            return;
        }

        switch (currentStatus) {

            case SUCCESS -> {

                paymentNotificationPublisher
                        .publishRefundSuccess(refund);
            }

            case FAILED -> {

                paymentNotificationPublisher
                        .publishRefundFailure(refund);
            }

            default -> {

                // No additional notification for
                // INITIATED, PENDING or CANCELLED.
            }
        }
    }


    // ==========================================
    // 21. MAP REFUND RESPONSE
    // ==========================================

    private PaymentRefundResponse mapToRefundResponse(
            PaymentRefund refund) {

        PaymentRefundResponse response =
                new PaymentRefundResponse();

        response.setId(refund.getId());

        response.setPaymentId(
                refund.getPayment().getId()
        );

        response.setPaymentTransactionId(
                refund.getPaymentTransaction().getId()
        );

        response.setRefundNumber(
                refund.getRefundNumber()
        );

        response.setAmount(refund.getAmount());

        response.setCurrency(refund.getCurrency());

        response.setRefundStatus(
                refund.getRefundStatus()
        );

        response.setRefundReason(
                refund.getRefundReason()
        );

        response.setGatewayStatus(
                refund.getGatewayStatus()
        );

        response.setFailureCode(
                refund.getFailureCode()
        );

        response.setFailureReason(
                refund.getFailureReason()
        );

        response.setProcessedAt(
                refund.getProcessedAt()
        );

        response.setRefundedAt(
                refund.getRefundedAt()
        );

        response.setFailedAt(
                refund.getFailedAt()
        );

        response.setCancelledAt(
                refund.getCancelledAt()
        );

        response.setCreatedAt(
                refund.getCreatedAt()
        );

        response.setUpdatedAt(
                refund.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 22. COMPLETE REFUND INITIATION
    // ==========================================

    @Transactional
    public PaymentRefundResponse completeRefundInitiation(
            RefundPreparation preparation,
            Refund gatewayRefund) {

        // 1. Validate preparation

        if (preparation == null
                || gatewayRefund == null) {

            throw new PaymentProcessingException(
                    "Invalid refund reconciliation request"
            );
        }

        // 2. Lock order

        Order order = findOrderForUpdate(
                preparation.orderId()
        );

        // 3. Lock payment

        Payment payment = findPaymentForUpdate(
                preparation.paymentId()
        );

        // 4. Lock payment transaction

        PaymentTransaction transaction =
                paymentTransactionRepository
                        .findByIdForUpdate(
                                preparation.transactionId()
                        )
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );

        // 5. Lock refund

        PaymentRefund refund =
                paymentRefundRepository
                        .findByIdForUpdate(
                                preparation.refundId()
                        )
                        .orElseThrow(() ->
                                new PaymentRefundNotFoundException(
                                        "Refund not found"
                                )
                        );

        // 6. Validate payment eligibility

        if (payment.getPaymentStatus()
                != PaymentStatus.SUCCESS

                && payment.getPaymentStatus()
                        != PaymentStatus.REFUNDED) {

            throw new InvalidPaymentStatusException(
                    "Payment is not eligible for refund reconciliation"
            );
        }

        if (transaction.getTransactionStatus()
                != PaymentTransactionStatus.SUCCESS) {

            throw new InvalidPaymentStatusException(
                    "Original payment transaction has not succeeded"
            );
        }

        // 7. Validate gateway association

        validateGatewayRefundAssociation(
                order,
                payment,
                transaction,
                refund,
                gatewayRefund
        );

        // 8. Capture previous refund status

        RefundStatus previousStatus =
                refund.getRefundStatus();

        // 9. Update refund status

        updateRefundStatus(
                refund,
                gatewayRefund
        );

        PaymentRefund savedRefund =
                paymentRefundRepository
                        .saveAndFlush(refund);

        // 10. Recalculate payment refund balance

        reconcilePaymentRefundBalance(
                order,
                payment
        );

        // 11. Publish refund status notification

        publishRefundStatusNotification(
                savedRefund,
                previousStatus
        );

        // 12. Return response

        return mapToRefundResponse(savedRefund);
    }


    // ==========================================
    // 23. GET REFUND PREPARATION
    // ==========================================

    @Transactional(readOnly = true)
    public RefundPreparation getRefundPreparation(
            Long refundId) {

        PaymentRefund refund =
                paymentRefundRepository
                        .findById(refundId)
                        .orElseThrow(() ->
                                new PaymentRefundNotFoundException(
                                        "Refund not found"
                                )
                        );

        return mapToPreparation(refund);
    }


    // ==========================================
    // 24. VALIDATE INDEPENDENT REFUND
    // ==========================================

    private void validateIndependentRefundAllowed(
            Long orderId) {

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByOrderIdForUpdate(orderId)
                        .orElse(null);

        cancellationValidationService
                .validateIndependentRefundAllowed(
                        cancellation
                );
    }


    // ==========================================
    // 25. LOCK CANCELLATION RECORD
    // ==========================================

    private OrderCancellation findCancellationForUpdate(
            Long cancellationId) {

        return orderCancellationRepository
                .findByIdForUpdate(cancellationId)
                .orElseThrow(() ->
                        new OrderCancellationNotFoundException(
                                cancellationId
                        )
                );
    }


    // ==========================================
    // 26. VALIDATE CANCELLATION REFUND ELIGIBILITY
    // ==========================================

    private void validateCancellationRefundEligibility(
            OrderCancellation cancellation,
            Order order,
            Payment payment) {

        if (cancellation.getCancellationStatus()
                    != OrderCancellationStatus.PROCESSING

                && cancellation.getCancellationStatus()
                    != OrderCancellationStatus.REFUND_PENDING) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation is not ready for refund processing"
            );
        }

        if (cancellation.isManualReviewRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires manual review"
            );
        }

        if (!cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation dispatch protection is missing"
            );
        }

        if (!cancellation.isRefundRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation does not require a refund"
            );
        }

        if (cancellation.getPayment() == null

                || !Objects.equals(
                        cancellation.getPayment().getId(),
                        payment.getId())) {

            throw new PaymentProcessingException(
                    "Cancellation payment association is invalid"
            );
        }

        if (!Objects.equals(
                cancellation.getOrder().getId(),
                order.getId())) {

            throw new PaymentProcessingException(
                    "Cancellation order association is invalid"
            );
        }

        cancellationValidationService
                .validateOrderStatus(order);

        cancellationValidationService
                .validatePaidOrder(
                        order,
                        payment
                );

        if (cancellation.getRefundAmount() == null

                || cancellation.getRefundAmount()
                        .signum() <= 0) {

            throw new InvalidRefundAmountException(
                    "Cancellation refund amount must be positive"
            );
        }

        if (!Objects.equals(
                cancellation.getCurrency(),
                payment.getCurrency())) {

            throw new PaymentProcessingException(
                    "Cancellation refund currency mismatch"
            );
        }

        if (cancellation.getOriginalPaidAmount()
                .compareTo(payment.getPaidAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Original paid amount has changed"
            );
        }

        String idempotencyKey =
                cancellation.getRefundIdempotencyKey();

        if (idempotencyKey == null

                || !idempotencyKey.matches(
                        "^[a-f0-9]{64}$")) {

            throw new PaymentProcessingException(
                    "Cancellation refund idempotency key is invalid"
            );
        }
    }


    // ==========================================
    // 27. BUILD CANCELLATION REFUND REQUEST
    // ==========================================

    private RefundRequest buildCancellationRefundRequest(
            OrderCancellation cancellation) {

        RefundRequest request = new RefundRequest();

        request.setAmount(
                cancellation.getRefundAmount()
        );

        request.setRefundReason(
                "Paid order cancellation: "
                + cancellation.getCancellationNumber()
        );

        request.setIdempotencyKey(
                cancellation.getRefundIdempotencyKey()
        );

        validateRefundRequest(request);

        return request;
    }


    // ==========================================
    // 28. VALIDATE EXISTING CANCELLATION REFUND
    // ==========================================

    private void validateExistingCancellationRefund(
            OrderCancellation cancellation,
            Payment payment,
            PaymentRefund refund,
            RefundRequest request) {

        validateExistingRefund(
                refund,
                payment.getId(),
                request
        );

        if (!Objects.equals(
                cancellation.getRefundIdempotencyKey(),
                refund.getIdempotencyKey())) {

            throw new IdempotencyConflictException(
                    "Cancellation refund idempotency key mismatch"
            );
        }

        if (!Objects.equals(
                cancellation.getCurrency(),
                refund.getCurrency())) {

            throw new PaymentProcessingException(
                    "Cancellation refund currency mismatch"
            );
        }

        if (cancellation.getPaymentRefund() != null

                && !Objects.equals(
                        cancellation.getPaymentRefund().getId(),
                        refund.getId())) {

            throw new PaymentProcessingException(
                    "Cancellation already references another refund"
            );
        }

        if (refund.getPaymentTransaction() == null

                || !Objects.equals(
                        refund.getPaymentTransaction()
                                .getPayment().getId(),
                        payment.getId())) {

            throw new PaymentProcessingException(
                    "Cancellation refund transaction mismatch"
            );
        }

        if (refund.getPaymentTransaction()
                .getTransactionStatus()
                != PaymentTransactionStatus.SUCCESS) {

            throw new PaymentProcessingException(
                    "Original payment transaction is not successful"
            );
        }
    }


    // ==========================================
    // 29. ASSOCIATE REFUND WITH CANCELLATION
    // ==========================================

    private void associateRefundWithCancellation(
            OrderCancellation cancellation,
            PaymentRefund refund) {

        if (cancellation.getPaymentRefund() != null

                && !Objects.equals(
                        cancellation.getPaymentRefund().getId(),
                        refund.getId())) {

            throw new PaymentProcessingException(
                    "Cannot replace existing cancellation refund"
            );
        }

        if (cancellation.isRefundConfirmed()) {

            if (refund.getRefundStatus()
                    != RefundStatus.SUCCESS) {

                throw new PaymentProcessingException(
                        "Confirmed refund has an inconsistent status"
                );
            }

            return;
        }

        cancellation.setPaymentRefund(refund);

        if (cancellation.getRefundInitiatedAt() == null) {

            cancellation.setRefundInitiatedAt(
                    LocalDateTime.now()
            );
        }

        if (cancellation.getCancellationStatus()
                == OrderCancellationStatus.PROCESSING

                && (refund.getRefundStatus()
                        == RefundStatus.INITIATED

                || refund.getRefundStatus()
                        == RefundStatus.PENDING)) {

            cancellationValidationService
                    .validateStatusTransition(
                            cancellation.getCancellationStatus(),
                            OrderCancellationStatus.REFUND_PENDING
                    );

            cancellation.setCancellationStatus(
                    OrderCancellationStatus.REFUND_PENDING
            );
        }

        cancellation.setNextRetryAt(
                LocalDateTime.now().plusMinutes(1)
        );

        orderCancellationRepository
                .saveAndFlush(cancellation);
    }


    // ==========================================
    // 30. VALIDATE CANCELLATION REFUND BALANCE
    // ==========================================

    private void validateCancellationRefundBalance(
            OrderCancellation cancellation,
            Payment payment) {

        cancellationValidationService
                .validatePaymentAmounts(payment);

        BigDecimal pendingAmount =
                paymentRefundRepository
                        .sumRefundAmountByPaymentIdAndStatuses(
                                payment.getId(),
                                Set.of(
                                        RefundStatus.INITIATED,
                                        RefundStatus.PENDING
                                )
                        );

        if (pendingAmount == null) {

            pendingAmount = BigDecimal.ZERO;
        }

        cancellationValidationService
                .validateNoPendingRefunds(
                        pendingAmount
                );

        BigDecimal successfulRefundAmount =
                paymentRefundRepository
                        .sumRefundAmountByPaymentIdAndStatuses(
                                payment.getId(),
                                Set.of(RefundStatus.SUCCESS)
                        );

        if (successfulRefundAmount == null) {

            successfulRefundAmount = BigDecimal.ZERO;
        }

        if (successfulRefundAmount.compareTo(
                payment.getRefundedAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Successful refund records are not reconciled"
            );
        }

        if (payment.getRefundedAmount().compareTo(
                cancellation.getPreviouslyRefundedAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Previously refunded amount has changed"
            );
        }

        BigDecimal remainingAmount =
                cancellationValidationService
                        .calculateRemainingRefundAmount(
                                payment
                        );

        if (remainingAmount.compareTo(
                cancellation.getRefundAmount()) != 0) {

            throw new InvalidRefundAmountException(
                    "Remaining refundable balance has changed"
            );
        }
    }


    // ==========================================
    // 31. PREPARE CANCELLATION REFUND
    // ==========================================

    @Transactional
    RefundPreparation prepareCancellationRefund(
            Long cancellationId) {

        if (cancellationId == null
                || cancellationId <= 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation ID is required"
            );
        }

        // 1. Identify parent order

        Long orderId =
                orderCancellationRepository
                        .findOrderIdByCancellationId(
                                cancellationId
                        )
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        // 2. Lock order first

        Order order = findOrderForUpdate(orderId);

        // 3. Lock cancellation

        OrderCancellation cancellation =
                findCancellationForUpdate(
                        cancellationId
                );

        if (cancellation.getPayment() == null) {

            throw new PaymentProcessingException(
                    "Cancellation payment is missing"
            );
        }

        // 4. Lock payment

        Payment payment =
                findPaymentForUpdate(
                        cancellation.getPayment().getId()
                );

        // 5. Validate cancellation eligibility

        validateCancellationRefundEligibility(
                cancellation,
                order,
                payment
        );

        // 6. Lock and validate shipment

        var shipment = shipmentRepository
                .findByOrderIdForUpdate(orderId)
                .orElse(null);

        cancellationValidationService
                .validateShipment(
                        order,
                        shipment
                );

        // 7. Build refund request using persisted data

        RefundRequest request =
                buildCancellationRefundRequest(
                        cancellation
                );

        String idempotencyKey =
                cancellation.getRefundIdempotencyKey();

        // 8. Reuse existing refund before checking balance

        var existingRefund =
                paymentRefundRepository
                        .findByIdempotencyKey(
                                idempotencyKey
                        );

        if (existingRefund.isPresent()) {

            PaymentRefund refund =
                    existingRefund.get();

            validateExistingCancellationRefund(
                    cancellation,
                    payment,
                    refund,
                    request
            );

            associateRefundWithCancellation(
                    cancellation,
                    refund
            );

            return mapToPreparation(refund);
        }

        // 9. Do not create a replacement for a missing
        // previously associated refund

        if (cancellation.getPaymentRefund() != null

                || cancellation.isRefundConfirmed()

                || cancellation.getRefundInitiatedAt() != null

                || cancellation.getCancellationStatus()
                        == OrderCancellationStatus.REFUND_PENDING) {

            throw new PaymentProcessingException(
                    "Existing cancellation refund requires reconciliation"
            );
        }

        // 10. Validate payment eligibility

        validatePaymentForRefund(payment);

        // 11. Validate cancellation financial snapshot

        validateCancellationRefundBalance(
                cancellation,
                payment
        );

        // 12. Find and lock successful payment transaction

        PaymentTransaction transaction =
                findSuccessfulTransaction(payment);

        // 13. Validate refundable balance

        validateRefundAmount(
                payment,
                transaction,
                request.getAmount()
        );

        // 14. Generate internal requester identity

        String requestedBy =
                "ORDER_CANCELLATION:"
                + cancellation.getRequestedByType().name()
                + ":"
                + cancellation.getCancellationNumber();

        // 15. Create refund using the exact persisted key

        PaymentRefund refund = createRefund(
                payment,
                transaction,
                request,
                requestedBy,
                idempotencyKey
        );

        // 16. Associate refund in the same transaction

        associateRefundWithCancellation(
                cancellation,
                refund
        );

        // 17. Publish refund initiated notification

        paymentNotificationPublisher
                .publishRefundInitiated(refund);

        // 18. Return preparation for gateway processing

        return mapToPreparation(refund);
    }


    // ==========================================
    // 32. GET CANCELLATION REFUND STATUS
    // ==========================================

    @Transactional(readOnly = true)
    RefundStatus getCancellationRefundStatus(
            Long cancellationId) {

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findById(cancellationId)
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        PaymentRefund refund =
                cancellation.getPaymentRefund();

        if (refund == null) {

            throw new PaymentRefundNotFoundException(
                    "Cancellation refund not found"
            );
        }

        return refund.getRefundStatus();
    }

}