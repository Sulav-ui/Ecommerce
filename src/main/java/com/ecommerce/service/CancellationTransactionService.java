package com.ecommerce.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.AdminCancellationRequest;
import com.ecommerce.dto.CancellationRetryRequest;
import com.ecommerce.dto.OrderCancellationRequest;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentRefund;
import com.ecommerce.entity.Shipment;

import com.ecommerce.enums.CancellationReason;
import com.ecommerce.enums.CancellationRequestedBy;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.RefundStatus;

import com.ecommerce.exception.OrderCancellationNotAllowedException;
import com.ecommerce.exception.OrderCancellationNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderCancellationRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.PaymentRepository;
import com.ecommerce.repository.PaymentRefundRepository;
import com.ecommerce.repository.ShipmentRepository;

@Service
public class CancellationTransactionService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final int RECONCILIATION_BATCH_SIZE = 100;

    private static final int RECONCILIATION_INTERVAL_MINUTES = 1;

    private static final int MAX_FAILURE_REASON_LENGTH = 1000;

    private static final int MAX_FAILURE_CODE_LENGTH = 100;

    private static final DateTimeFormatter NUMBER_DATE_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd");


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final OrderCancellationRepository cancellationRepository;

    private final OrderRepository orderRepository;

    private final CustomerRepository customerRepository;

    private final PaymentRepository paymentRepository;

    private final PaymentRefundRepository paymentRefundRepository;

    private final ShipmentRepository shipmentRepository;

    private final CancellationValidationService validationService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationTransactionService(
            OrderCancellationRepository cancellationRepository,
            OrderRepository orderRepository,
            CustomerRepository customerRepository,
            PaymentRepository paymentRepository,
            PaymentRefundRepository paymentRefundRepository,
            ShipmentRepository shipmentRepository,
            CancellationValidationService validationService) {

        this.cancellationRepository = cancellationRepository;
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.paymentRepository = paymentRepository;
        this.paymentRefundRepository = paymentRefundRepository;
        this.shipmentRepository = shipmentRepository;
        this.validationService = validationService;
    }


    // ==========================================
    // 4. CANCELLATION PROCESSING SNAPSHOT
    // ==========================================

    public record CancellationPreparation(
            Long cancellationId,
            Long orderId,
            Long paymentId,
            Long paymentRefundId,
            String cancellationNumber,
            BigDecimal refundAmount,
            String currency,
            String refundIdempotencyKey,
            OrderCancellationStatus cancellationStatus,
            boolean refundRequired,
            boolean refundConfirmed,
            boolean financiallyReconciled,
            boolean manualReviewRequired,
            Long version
    ) {}


    // ==========================================
    // 5. INTERNAL LOCKED CANCELLATION CONTEXT
    // ==========================================

    private record LockedCancellationContext(
            Order order,
            OrderCancellation cancellation,
            Payment payment,
            Shipment shipment
    ) {}


    // ==========================================
    // 6. GET AUTHENTICATED REQUESTER
    // ==========================================

    private Customer getRequester(String email) {

        if (email == null || email.isBlank()) {
            throw new AccessDeniedException(
                    "Authenticated requester is required"
            );
        }

        Customer requester = customerRepository
                .findByEmail(email.strip())
                .orElseThrow(
                        () -> new AccessDeniedException(
                                "Requester account not found"
                        )
                );

        validationService.validateActiveRequester(requester);

        return requester;
    }


    // ==========================================
    // 7. GENERATE CANCELLATION NUMBER
    // ==========================================

    private String generateCancellationNumber() {

        String date = LocalDateTime.now()
                .format(NUMBER_DATE_FORMAT);

        String randomPart = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase();

        return "CAN-" + date + "-" + randomPart;
    }


    // ==========================================
    // 8. GENERATE SHA-256 HASH
    // ==========================================

    private String sha256(String value) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }


    // ==========================================
    // 9. GENERATE SCOPED IDEMPOTENCY KEY
    // ==========================================

    private String generateScopedIdempotencyKey(
            Long requesterId,
            Long orderId,
            CancellationRequestedBy requestedByType,
            String clientIdempotencyKey) {

        validationService.validateIdempotencyKey(
                clientIdempotencyKey
        );

        String scopedValue =
                "ORDER_CANCELLATION:"
                + requestedByType.name()
                + ":"
                + requesterId
                + ":"
                + orderId
                + ":"
                + clientIdempotencyKey;

        return sha256(scopedValue);
    }


    // ==========================================
    // 10. GENERATE REFUND IDEMPOTENCY KEY
    // ==========================================

    private String generateRefundIdempotencyKey(
            OrderCancellation cancellation) {

        return sha256(
                "CANCELLATION_REFUND:"
                + cancellation.getCancellationNumber()
                + ":INITIAL"
        );
    }


    // ==========================================
    // 11. LOCK CUSTOMER ORDER
    // ==========================================

    private Order lockCustomerOrder(
            Long orderId,
            Long customerId) {

        return orderRepository
                .findByIdAndCustomerIdForUpdate(
                        orderId,
                        customerId
                )
                .orElseThrow(
                        () -> new OrderCancellationNotFoundException(
                                "Order not found"
                        )
                );
    }


    // ==========================================
    // 12. LOCK ORDER
    // ==========================================

    private Order lockOrder(Long orderId) {

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(
                        () -> new OrderCancellationNotFoundException(
                                "Order not found with ID: "
                                + orderId
                        )
                );
    }


    // ==========================================
    // 13. LOCK PAYMENT
    // ==========================================

    private Payment lockPayment(Long orderId) {

        return paymentRepository
                .findByOrderIdForUpdate(orderId)
                .orElseThrow(
                        () -> new OrderCancellationNotAllowedException(
                                "Payment record is required "
                                + "for paid order cancellation"
                        )
                );
    }


    // ==========================================
    // 14. LOCK SHIPMENT
    // ==========================================

    private Shipment lockShipment(Long orderId) {

        return shipmentRepository
                .findByOrderIdForUpdate(orderId)
                .orElse(null);
    }


    // ==========================================
    // 15. LOCK EXISTING CANCELLATION CONTEXT
    // ==========================================

    private LockedCancellationContext lockCancellationContext(
            Long cancellationId) {

        Long orderId = cancellationRepository
                .findOrderIdByCancellationId(cancellationId)
                .orElseThrow(
                        () -> new OrderCancellationNotFoundException(
                                cancellationId
                        )
                );

        Order order = lockOrder(orderId);

        OrderCancellation cancellation =
                cancellationRepository
                        .findByIdForUpdate(cancellationId)
                        .orElseThrow(
                                () -> new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        Payment payment = lockPayment(orderId);

        Shipment shipment = lockShipment(orderId);

        return new LockedCancellationContext(
                order,
                cancellation,
                payment,
                shipment
        );
    }


    // ==========================================
    // 16. GET PENDING REFUND AMOUNT
    // ==========================================

    private BigDecimal getPendingRefundAmount(
            Long paymentId) {

        BigDecimal amount =
                paymentRefundRepository
                        .sumCancellationRefundAmounts(
                                paymentId,
                                List.of(
                                        RefundStatus.INITIATED,
                                        RefundStatus.PENDING
                                )
                        );

        return amount == null
                ? BigDecimal.ZERO
                : amount;
    }


    // ==========================================
    // 17. GET SUCCESSFUL REFUND AMOUNT
    // ==========================================

    private BigDecimal getSuccessfulRefundAmount(
            Long paymentId) {

        BigDecimal amount =
                paymentRefundRepository
                        .sumCancellationRefundAmounts(
                                paymentId,
                                List.of(RefundStatus.SUCCESS)
                        );

        return amount == null
                ? BigDecimal.ZERO
                : amount;
    }


    // ==========================================
    // 18. CREATE CUSTOMER CANCELLATION
    // ==========================================

    @Transactional
    public CancellationPreparation createCustomerCancellation(
            String email,
            OrderCancellationRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Cancellation request is required"
            );
        }

        Customer requester = getRequester(email);

        validationService.validateCustomerRequester(
                requester
        );

        Order order = lockCustomerOrder(
                request.getOrderId(),
                requester.getId()
        );

        return createCancellation(
                order,
                requester,
                CancellationRequestedBy.CUSTOMER,
                request.getCancellationReason(),
                request.getReasonDescription(),
                request.getIdempotencyKey()
        );
    }


    // ==========================================
    // 19. CREATE ADMIN CANCELLATION
    // ==========================================

    @Transactional
    public CancellationPreparation createAdminCancellation(
            String email,
            AdminCancellationRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Administrator cancellation request is required"
            );
        }

        Customer requester = getRequester(email);

        validationService.validateAdminRequester(
                requester
        );

        Order order = lockOrder(request.getOrderId());

        return createCancellation(
                order,
                requester,
                CancellationRequestedBy.ADMIN,
                request.getCancellationReason(),
                request.getReasonDescription(),
                request.getIdempotencyKey()
        );
    }


    // ==========================================
    // 20. CREATE CANCELLATION RECORD
    // ==========================================

    private CancellationPreparation createCancellation(
            Order order,
            Customer requester,
            CancellationRequestedBy requestedByType,
            CancellationReason cancellationReason,
            String reasonDescription,
            String clientIdempotencyKey) {

        validationService.validateRequester(
                order,
                requester,
                requestedByType
        );

        String normalizedDescription =
                validationService.normalizeDescription(
                        reasonDescription
                );

        String scopedIdempotencyKey =
                generateScopedIdempotencyKey(
                        requester.getId(),
                        order.getId(),
                        requestedByType,
                        clientIdempotencyKey
                );

        OrderCancellation existingCancellation =
                cancellationRepository
                        .findByOrderIdForUpdate(order.getId())
                        .orElse(null);

        // Return the existing result for an identical request.

        if (existingCancellation != null) {

            validationService.validateIdempotentRequest(
                    existingCancellation,
                    order.getId(),
                    requester.getId(),
                    requestedByType,
                    cancellationReason,
                    normalizedDescription,
                    scopedIdempotencyKey
            );

            return mapToPreparation(existingCancellation);
        }

        Payment payment = lockPayment(order.getId());

        Shipment shipment = lockShipment(order.getId());

        BigDecimal pendingRefundAmount =
                getPendingRefundAmount(payment.getId());

        validationService.validateNewCancellation(
                order,
                payment,
                shipment,
                null,
                requester,
                requestedByType,
                cancellationReason,
                normalizedDescription,
                clientIdempotencyKey,
                pendingRefundAmount
        );

        BigDecimal successfulRefundAmount =
                getSuccessfulRefundAmount(payment.getId());

        if (successfulRefundAmount.compareTo(
                payment.getRefundedAmount()) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Existing refund records must be reconciled"
            );
        }

        BigDecimal refundAmount =
                validationService
                        .calculateRemainingRefundAmount(payment);

        LocalDateTime now = LocalDateTime.now();

        OrderCancellation cancellation =
                new OrderCancellation();

        cancellation.setCancellationNumber(
                generateCancellationNumber()
        );

        cancellation.setIdempotencyKey(
                scopedIdempotencyKey
        );

        cancellation.setOrder(order);

        cancellation.setRequestedBy(requester);

        cancellation.setRequestedByType(
                requestedByType
        );

        cancellation.setCancellationReason(
                cancellationReason
        );

        cancellation.setReasonDescription(
                normalizedDescription
        );

        cancellation.setCancellationStatus(
                OrderCancellationStatus.REQUESTED
        );

        cancellation.setOriginalOrderStatus(
                order.getOrderStatus()
        );

        cancellation.setPayment(payment);

        cancellation.setOriginalPaidAmount(
                payment.getPaidAmount()
        );

        cancellation.setPreviouslyRefundedAmount(
                payment.getRefundedAmount()
        );

        cancellation.setRefundAmount(refundAmount);

        cancellation.setConfirmedRefundAmount(
                BigDecimal.ZERO
        );

        cancellation.setCurrency(
                payment.getCurrency()
        );

        cancellation.setRefundRequired(
                refundAmount.signum() > 0
        );

        cancellation.setRefundConfirmed(false);

        cancellation.setDispatchBlocked(true);

        cancellation.setInventoryRestored(false);

        cancellation.setShipmentCancelled(false);

        cancellation.setRetryCount(0);

        cancellation.setManualReviewRequired(false);

        cancellation.setRequestedAt(now);

        cancellation.setNextRetryAt(now);

        OrderCancellation savedCancellation =
                cancellationRepository.saveAndFlush(
                        cancellation
                );

        return mapToPreparation(savedCancellation);
    }


    // ==========================================
    // 21. PREPARE CANCELLATION PROCESSING
    // ==========================================

    @Transactional
    public CancellationPreparation prepareProcessing(
            Long cancellationId) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (cancellation.isTerminal()) {
            return mapToPreparation(cancellation);
        }

        if (cancellation.isManualReviewRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires manual review"
            );
        }

        // Failed operations must use the controlled retry path.

        if (cancellation.isFailed()) {

            throw new OrderCancellationNotAllowedException(
                    "Failed cancellation requires safe retry"
            );
        }

        validationService.validateOrderStatus(
                context.order()
        );

        validationService.validatePaidOrder(
                context.order(),
                context.payment()
        );

        validationService.validateShipment(
                context.order(),
                context.shipment()
        );

        LocalDateTime now = LocalDateTime.now();

        if (cancellation.isRequested()) {

            validationService.validateStatusTransition(
                    cancellation.getCancellationStatus(),
                    OrderCancellationStatus.PROCESSING
            );

            cancellation.setCancellationStatus(
                    OrderCancellationStatus.PROCESSING
            );

            cancellation.setProcessingStartedAt(now);
        }

        if (cancellation.isRefundRequired()
                && !cancellation.isRefundConfirmed()
                && cancellation.getRefundIdempotencyKey() == null) {

            cancellation.setRefundIdempotencyKey(
                    generateRefundIdempotencyKey(cancellation)
            );
        }

        cancellation.setLastReconciledAt(now);

        cancellation.setNextRetryAt(
                now.plusMinutes(
                        RECONCILIATION_INTERVAL_MINUTES
                )
        );

        OrderCancellation savedCancellation =
                cancellationRepository.saveAndFlush(
                        cancellation
                );

        return mapToPreparation(savedCancellation);
    }


    // ==========================================
    // 22. VALIDATE REFUND ASSOCIATION
    // ==========================================

    private void validateRefundAssociation(
            OrderCancellation cancellation,
            PaymentRefund refund) {

        if (refund == null
                || refund.getPayment() == null) {

            throw new OrderCancellationNotAllowedException(
                    "Valid payment refund is required"
            );
        }

        if (!Objects.equals(
                cancellation.getPayment().getId(),
                refund.getPayment().getId())) {

            throw new OrderCancellationNotAllowedException(
                    "Refund does not belong "
                    + "to the cancellation payment"
            );
        }

        if (refund.getAmount() == null
                || refund.getAmount().compareTo(
                        cancellation.getRefundAmount()) != 0) {

            throw new OrderCancellationNotAllowedException(
                    "Refund amount does not match cancellation"
            );
        }

        if (!Objects.equals(
                cancellation.getCurrency(),
                refund.getCurrency())) {

            throw new OrderCancellationNotAllowedException(
                    "Refund currency does not match cancellation"
            );
        }

        if (!Objects.equals(
                cancellation.getRefundIdempotencyKey(),
                refund.getIdempotencyKey())) {

            throw new OrderCancellationNotAllowedException(
                    "Refund idempotency key does not match"
            );
        }

        if (cancellation.getPaymentRefund() != null
                && !Objects.equals(
                        cancellation.getPaymentRefund().getId(),
                        refund.getId())) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation already has "
                    + "an associated refund operation"
            );
        }
    }


    // ==========================================
    // 23. ASSOCIATE EXISTING REFUND
    // ==========================================

    @Transactional
    public CancellationPreparation associateRefund(
            Long cancellationId,
            Long refundId) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (cancellation.isTerminal()) {
            return mapToPreparation(cancellation);
        }

        if (!cancellation.isProcessing()
                && !cancellation.isRefundPending()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation is not ready for refund association"
            );
        }

        if (!cancellation.isRefundRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation does not require a refund"
            );
        }

        PaymentRefund refund = paymentRefundRepository
                .findById(refundId)
                .orElseThrow(
                        () -> new OrderCancellationNotAllowedException(
                                "Refund record not found"
                        )
                );

        validateRefundAssociation(
                cancellation,
                refund
        );

        LocalDateTime now = LocalDateTime.now();

        cancellation.setPaymentRefund(refund);

        if (cancellation.getRefundInitiatedAt() == null) {

            cancellation.setRefundInitiatedAt(now);
        }

        if (cancellation.isProcessing()) {

            validationService.validateStatusTransition(
                    cancellation.getCancellationStatus(),
                    OrderCancellationStatus.REFUND_PENDING
            );

            cancellation.setCancellationStatus(
                    OrderCancellationStatus.REFUND_PENDING
            );
        }

        cancellation.setNextRetryAt(
                now.plusMinutes(
                        RECONCILIATION_INTERVAL_MINUTES
                )
        );

        return mapToPreparation(
                cancellationRepository.saveAndFlush(
                        cancellation
                )
        );
    }


    // ==========================================
    // 24. RECORD VERIFIED REFUND SUCCESS
    // ==========================================

    @Transactional
    public CancellationPreparation confirmRefundSuccess(
            Long cancellationId,
            Long refundId) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (cancellation.isCompleted()) {
            return mapToPreparation(cancellation);
        }

        if (cancellation.isRejected()) {

            throw new OrderCancellationNotAllowedException(
                    "Rejected cancellation cannot confirm a refund"
            );
        }

        if (!cancellation.isProcessing()
                && !cancellation.isRefundPending()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires recovery before "
                    + "refund confirmation"
            );
        }

        if (!cancellation.isRefundRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation does not require a refund"
            );
        }

        PaymentRefund refund = paymentRefundRepository
                .findById(refundId)
                .orElseThrow(
                        () -> new OrderCancellationNotAllowedException(
                                "Refund record not found"
                        )
                );

        validateRefundAssociation(
                cancellation,
                refund
        );

        if (refund.getRefundStatus() != RefundStatus.SUCCESS) {

            throw new OrderCancellationNotAllowedException(
                    "Refund success has not been verified"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        cancellation.setPaymentRefund(refund);

        cancellation.setConfirmedRefundAmount(
                refund.getAmount()
        );

        cancellation.setRefundConfirmed(true);

        if (cancellation.getRefundInitiatedAt() == null) {

            cancellation.setRefundInitiatedAt(now);
        }

        if (cancellation.getRefundConfirmedAt() == null) {

            cancellation.setRefundConfirmedAt(now);
        }

        // A confirmed refund cannot remain REFUND_PENDING.
        // Validate the transition before changing the status.

        validationService.validateStatusTransition(
                cancellation.getCancellationStatus(),
                OrderCancellationStatus.PROCESSING
        );

        cancellation.setCancellationStatus(
                OrderCancellationStatus.PROCESSING
        );

        cancellation.setLastReconciledAt(now);

        cancellation.setNextRetryAt(now);

        validationService.validateFinancialReconciliation(
                cancellation,
                context.payment(),
                getSuccessfulRefundAmount(
                        context.payment().getId()
                ),
                getPendingRefundAmount(
                        context.payment().getId()
                )
        );

        return mapToPreparation(
                cancellationRepository.saveAndFlush(
                        cancellation
                )
        );
    }


    // ==========================================
    // 25. VALIDATE FINANCIAL COMPLETION
    // ==========================================

    @Transactional
    public CancellationPreparation verifyFinancialCompletion(
            Long cancellationId) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (cancellation.isCompleted()) {
            return mapToPreparation(cancellation);
        }

        validationService.validateCancellationCompletion(
                cancellation,
                context.payment(),
                context.shipment(),
                getSuccessfulRefundAmount(
                        context.payment().getId()
                ),
                getPendingRefundAmount(
                        context.payment().getId()
                )
        );

        return mapToPreparation(cancellation);
    }


    // ==========================================
    // 26. NORMALIZE FAILURE INFORMATION
    // ==========================================

    private String truncate(
            String value,
            int maximumLength) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String normalized = value.strip();

        if (normalized.length() <= maximumLength) {
            return normalized;
        }

        return normalized.substring(
                0,
                maximumLength
        );
    }


    // ==========================================
    // 27. CALCULATE RETRY DELAY
    // ==========================================

    private long calculateRetryDelayMinutes(
            int retryCount) {

        return Math.min(
                60L,
                1L << Math.min(retryCount, 6)
        );
    }


    // ==========================================
    // 28. RECORD CANCELLATION FAILURE
    // ==========================================

    @Transactional
    public CancellationPreparation markFailed(
            Long cancellationId,
            String failureCode,
            String failureReason,
            boolean manualReviewRequired) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (cancellation.isTerminal()) {
            return mapToPreparation(cancellation);
        }

        if (!cancellation.isProcessing()
                && !cancellation.isRefundPending()
                && !cancellation.isFailed()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation cannot be marked failed "
                    + "in its current status"
            );
        }

        validationService.validateStatusTransition(
                cancellation.getCancellationStatus(),
                OrderCancellationStatus.FAILED
        );

        LocalDateTime now = LocalDateTime.now();

        String normalizedReason = truncate(
                failureReason,
                MAX_FAILURE_REASON_LENGTH
        );

        cancellation.setCancellationStatus(
                OrderCancellationStatus.FAILED
        );

        cancellation.setFailureCode(
                truncate(
                        failureCode,
                        MAX_FAILURE_CODE_LENGTH
                )
        );

        cancellation.setFailureReason(
                normalizedReason != null
                        ? normalizedReason
                        : "Cancellation processing failed"
        );

        cancellation.setFailedAt(now);

        cancellation.setDispatchBlocked(true);

        boolean requiresManualReview =
                cancellation.isManualReviewRequired()
                || manualReviewRequired
                || cancellation.getRetryCount()
                        >= validationService.getMaxRetryCount();

        cancellation.setManualReviewRequired(
                requiresManualReview
        );

        if (requiresManualReview) {

            cancellation.setNextRetryAt(null);

        } else {

            cancellation.setNextRetryAt(
                    now.plusMinutes(
                            calculateRetryDelayMinutes(
                                    cancellation.getRetryCount()
                            )
                    )
            );
        }

        return mapToPreparation(
                cancellationRepository.saveAndFlush(
                        cancellation
                )
        );
    }


    // ==========================================
    // 29. PREPARE ADMIN RETRY
    // ==========================================

    @Transactional
    public CancellationPreparation prepareAdminRetry(
            String email,
            Long cancellationId,
            CancellationRetryRequest request) {

        if (request == null) {

            throw new IllegalArgumentException(
                    "Cancellation retry request is required"
            );
        }

        Customer requester = getRequester(email);

        validationService.validateAdminRequester(
                requester
        );

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        validationService.validateRetryRequest(
                cancellation,
                requester,
                request.getVersion(),
                request.getRetryReason()
        );

        return prepareRetry(context);
    }


    // ==========================================
    // 30. PREPARE AUTOMATIC RETRY
    // ==========================================

    @Transactional
    public CancellationPreparation prepareAutomaticRetry(
            Long cancellationId) {

        LockedCancellationContext context =
                lockCancellationContext(cancellationId);

        OrderCancellation cancellation =
                context.cancellation();

        if (!validationService.isRetryCandidate(
                cancellation)) {

            return mapToPreparation(cancellation);
        }

        if (!cancellation.isRetryDue(
                LocalDateTime.now())) {

            return mapToPreparation(cancellation);
        }

        return prepareRetry(context);
    }


    // ==========================================
    // 31. PREPARE CONTROLLED RETRY
    // ==========================================

    private CancellationPreparation prepareRetry(
            LockedCancellationContext context) {

        OrderCancellation cancellation =
                context.cancellation();

        validationService.validateOrderStatus(
                context.order()
        );

        validationService.validatePaidOrder(
                context.order(),
                context.payment()
        );

        validationService.validateShipment(
                context.order(),
                context.shipment()
        );

        validationService.validateStatusTransition(
                cancellation.getCancellationStatus(),
                OrderCancellationStatus.PROCESSING
        );

        LocalDateTime now = LocalDateTime.now();

        cancellation.setCancellationStatus(
                OrderCancellationStatus.PROCESSING
        );

        cancellation.setRetryCount(
                cancellation.getRetryCount() + 1
        );

        cancellation.setLastRetryAt(now);

        cancellation.setProcessingStartedAt(now);

        cancellation.setNextRetryAt(
                now.plusMinutes(
                        RECONCILIATION_INTERVAL_MINUTES
                )
        );

        cancellation.setDispatchBlocked(true);

        // Never generate a replacement refund key here.
        // Existing gateway operations must be reconciled first.

        return mapToPreparation(
                cancellationRepository.saveAndFlush(
                        cancellation
                )
        );
    }


    // ==========================================
    // 32. GET RECONCILIATION CANDIDATES
    // ==========================================

    @Transactional(readOnly = true)
    public List<Long> getReconciliationCandidateIds() {

        LocalDateTime now = LocalDateTime.now();

        return cancellationRepository
                .findReconciliationCandidateIds(
                        List.of(
                                OrderCancellationStatus.REQUESTED,
                                OrderCancellationStatus.PROCESSING,
                                OrderCancellationStatus.REFUND_PENDING
                        ),
                        now,
                        now.minusMinutes(
                                RECONCILIATION_INTERVAL_MINUTES
                        ),
                        PageRequest.of(
                                0,
                                RECONCILIATION_BATCH_SIZE
                        )
                );
    }


    // ==========================================
    // 33. GET FAILED CANCELLATIONS DUE FOR RETRY
    // ==========================================

    @Transactional(readOnly = true)
    public List<Long> getRetryDueCancellationIds() {

        return cancellationRepository
                .findRetryDueCancellationIds(
                        OrderCancellationStatus.FAILED,
                        LocalDateTime.now(),
                        validationService.getMaxRetryCount(),
                        PageRequest.of(
                                0,
                                RECONCILIATION_BATCH_SIZE
                        )
                );
    }


    // ==========================================
    // 34. GET INTERRUPTED PROCESSING IDS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Long> getInterruptedProcessingIds() {

        return cancellationRepository
                .findInterruptedProcessingIds(
                        OrderCancellationStatus.PROCESSING,
                        LocalDateTime.now().minusMinutes(5),
                        PageRequest.of(
                                0,
                                RECONCILIATION_BATCH_SIZE
                        )
                );
    }


    // ==========================================
    // 35. GET CURRENT PROCESSING SNAPSHOT
    // ==========================================

    @Transactional(readOnly = true)
    public CancellationPreparation getPreparation(
            Long cancellationId) {

        OrderCancellation cancellation =
                cancellationRepository
                        .findById(cancellationId)
                        .orElseThrow(
                                () -> new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        return mapToPreparation(cancellation);
    }


    // ==========================================
    // 36. MAP CANCELLATION PREPARATION
    // ==========================================

    private CancellationPreparation mapToPreparation(
            OrderCancellation cancellation) {

        Long paymentId =
                cancellation.getPayment() != null
                        ? cancellation.getPayment().getId()
                        : null;

        Long paymentRefundId =
                cancellation.getPaymentRefund() != null
                        ? cancellation.getPaymentRefund().getId()
                        : null;

        return new CancellationPreparation(
                cancellation.getId(),
                cancellation.getOrder().getId(),
                paymentId,
                paymentRefundId,
                cancellation.getCancellationNumber(),
                cancellation.getRefundAmount(),
                cancellation.getCurrency(),
                cancellation.getRefundIdempotencyKey(),
                cancellation.getCancellationStatus(),
                cancellation.isRefundRequired(),
                cancellation.isRefundConfirmed(),
                cancellation.isFinanciallyReconciled(),
                cancellation.isManualReviewRequired(),
                cancellation.getVersion()
        );
    }
}