package com.ecommerce.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.RefundPreparation;
import com.ecommerce.dto.RefundRequest;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentRefund;
import com.ecommerce.entity.PaymentTransaction;

import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentTransactionStatus;
import com.ecommerce.enums.RefundStatus;

import com.ecommerce.exception.IdempotencyConflictException;
import com.ecommerce.exception.InvalidPaymentStatusException;
import com.ecommerce.exception.InvalidRefundAmountException;
import com.ecommerce.exception.OrderNotFoundException;
import com.ecommerce.exception.PaymentNotFoundException;
import com.ecommerce.exception.PaymentProcessingException;
import com.ecommerce.exception.PaymentTransactionNotFoundException;

import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.PaymentRepository;
import com.ecommerce.repository.PaymentRefundRepository;
import com.ecommerce.repository.PaymentTransactionRepository;
import java.time.LocalDateTime;
import java.util.Map;

import com.ecommerce.dto.PaymentRefundResponse;
import com.ecommerce.exception.PaymentRefundNotFoundException;

import com.stripe.model.Refund;

@Service
public class RefundTransactionService {

    private final OrderRepository orderRepository;

    private final PaymentRepository paymentRepository;

    private final PaymentTransactionRepository
            paymentTransactionRepository;

    private final PaymentRefundRepository
            paymentRefundRepository;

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
            PaymentRefundRepository paymentRefundRepository) {

        this.orderRepository = orderRepository;

        this.paymentRepository = paymentRepository;

        this.paymentTransactionRepository =
                paymentTransactionRepository;

        this.paymentRefundRepository =
                paymentRefundRepository;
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
    // 15. PREPARE REFUND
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

        // Identify the parent order

        Payment existingPayment =
                findPaymentOrThrow(paymentId);

        Long orderId =
                existingPayment.getOrder().getId();

        // Maintain consistent locking order

        findOrderForUpdate(orderId);

        Payment payment =
                findPaymentForUpdate(paymentId);

        // Generate payment-scoped idempotency key

        String idempotencyKey =
                generateRefundIdempotencyKey(

                        paymentId,

                        request.getIdempotencyKey()
                );

        // Check for an existing refund request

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

        // Validate payment eligibility

        validatePaymentForRefund(payment);

        // Lock successful transaction

        PaymentTransaction transaction =
                findSuccessfulTransaction(payment);

        // Validate remaining refundable balance

        validateRefundAmount(
                payment,
                transaction,
                request.getAmount()
        );

        // Persist refund before calling Stripe

        PaymentRefund refund = createRefund(

                payment,

                transaction,

                request,

                requestedBy,

                idempotencyKey
        );

        return mapToPreparation(refund);
    }
    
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

        // Validate internal associations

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

        // Validate gateway refund identifier

        if (refund.getGatewayRefundId() != null
                && !refund.getGatewayRefundId()
                        .equals(gatewayRefund.getId())) {

            throw new PaymentProcessingException(
                    "Gateway refund identifier mismatch"
            );
        }

        // Validate PaymentIntent identifier

        if (transaction.getGatewayPaymentIntentId() == null
                || !transaction.getGatewayPaymentIntentId()
                        .equals(gatewayRefund.getPaymentIntent())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }

        // Validate amount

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

        // Validate currency

        if (!refund.getCurrency().equalsIgnoreCase(
                gatewayRefund.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway refund currency mismatch"
            );
        }

        // Validate metadata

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
    
    private void reconcilePaymentRefundBalance(
            Order order,
            Payment payment) {

        // Calculate all successful refunds

        BigDecimal totalRefunded =
                paymentRefundRepository
                        .sumRefundAmountByPaymentIdAndStatuses(

                                payment.getId(),

                                Set.of(RefundStatus.SUCCESS)
                        );

        if (totalRefunded == null) {

            totalRefunded = BigDecimal.ZERO;
        }

        // Validate refund balance

        if (totalRefunded.compareTo(
                BigDecimal.ZERO) < 0

                || totalRefunded.compareTo(
                        payment.getPaidAmount()) > 0) {

            throw new PaymentProcessingException(
                    "Invalid payment refund balance"
            );
        }

        // Update refunded amount

        payment.setRefundedAmount(totalRefunded);

        // Full refund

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

            // Partial refund

            payment.setPaymentStatus(
                    PaymentStatus.SUCCESS
            );

            order.setPaymentStatus(
                    PaymentStatus.SUCCESS
            );
        }

        paymentRepository.saveAndFlush(payment);

        orderRepository.saveAndFlush(order);
    }
    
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

        // 8. Update refund status

        updateRefundStatus(
                refund,
                gatewayRefund
        );

        PaymentRefund savedRefund =
                paymentRefundRepository
                        .saveAndFlush(refund);

        // 9. Recalculate payment refund balance

        reconcilePaymentRefundBalance(
                order,
                payment
        );

        // 10. Return response

        return mapToRefundResponse(savedRefund);
    }
    
    @Transactional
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

}