package com.ecommerce.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.dto.PageResponse;
import com.ecommerce.dto.PaymentResponse;
import com.ecommerce.dto.PaymentRefundResponse;
import com.ecommerce.dto.PaymentTransactionResponse;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentRefund;
import com.ecommerce.entity.PaymentTransaction;

import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.RefundStatus;

import com.ecommerce.exception.InvalidCredentialsException;
import com.ecommerce.exception.PaymentNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.PaymentRepository;
import com.ecommerce.repository.PaymentRefundRepository;
import com.ecommerce.repository.PaymentTransactionRepository;

import com.ecommerce.util.PaymentPagination;

@Service
@Transactional(readOnly = true)
public class PaymentHistoryService {

    private final CustomerRepository customerRepository;

    private final PaymentRepository paymentRepository;

    private final PaymentTransactionRepository
            paymentTransactionRepository;

    private final PaymentRefundRepository
            paymentRefundRepository;

    private static final Set<RefundStatus>
            PENDING_REFUND_STATUSES = Set.of(
                    RefundStatus.INITIATED,
                    RefundStatus.PENDING
            );


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentHistoryService(
            CustomerRepository customerRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            PaymentRefundRepository paymentRefundRepository) {

        this.customerRepository = customerRepository;

        this.paymentRepository = paymentRepository;

        this.paymentTransactionRepository =
                paymentTransactionRepository;

        this.paymentRefundRepository =
                paymentRefundRepository;
    }


    // ==========================================
    // 2. FIND AUTHENTICATED CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        if (email == null || email.isBlank()) {

            throw new InvalidCredentialsException(
                    "Invalid customer identity"
            );
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        Customer customer =
                customerRepository
                        .findByEmail(normalizedEmail)
                        .orElseThrow(() ->
                                new InvalidCredentialsException(
                                        "Customer not found"
                                )
                        );

        if (!customer.isActive()) {

            throw new InvalidCredentialsException(
                    "Customer account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 3. VALIDATE IDENTIFIER
    // ==========================================

    private void validateId(Long id, String fieldName) {

        if (id == null || id <= 0) {

            throw new IllegalArgumentException(
                    "Invalid " + fieldName
            );
        }
    }


    // ==========================================
    // 4. FIND PAYMENT
    // ==========================================

    private Payment findPaymentOrThrow(Long paymentId) {

        validateId(paymentId, "payment ID");

        return paymentRepository
                .findById(paymentId)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found"
                        )
                );
    }


    // ==========================================
    // 5. FIND CUSTOMER-OWNED PAYMENT
    // ==========================================

    private Payment findOwnedPayment(
            Long paymentId,
            Long customerId) {

        validateId(paymentId, "payment ID");

        return paymentRepository
                .findByIdAndOrderCustomerId(
                        paymentId,
                        customerId
                )
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found"
                        )
                );
    }


    // ==========================================
    // 6. MAP PAYMENT TRANSACTION
    // ==========================================

    private PaymentTransactionResponse mapTransaction(
            PaymentTransaction transaction) {

        PaymentTransactionResponse response =
                new PaymentTransactionResponse();

        response.setId(transaction.getId());

        response.setPaymentId(
                transaction.getPayment().getId()
        );

        response.setTransactionNumber(
                transaction.getTransactionNumber()
        );

        response.setAttemptNumber(
                transaction.getAttemptNumber()
        );

        response.setTransactionStatus(
                transaction.getTransactionStatus()
        );

        response.setAmount(transaction.getAmount());

        response.setCurrency(transaction.getCurrency());

        response.setGatewayStatus(
                transaction.getGatewayStatus()
        );

        response.setFailureCode(
                transaction.getFailureCode()
        );

        response.setFailureReason(
                transaction.getFailureReason()
        );

        response.setProcessingAt(
                transaction.getProcessingAt()
        );

        response.setSucceededAt(
                transaction.getSucceededAt()
        );

        response.setFailedAt(
                transaction.getFailedAt()
        );

        response.setCancelledAt(
                transaction.getCancelledAt()
        );

        response.setCreatedAt(
                transaction.getCreatedAt()
        );

        response.setUpdatedAt(
                transaction.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 7. MAP PAYMENT REFUND
    // ==========================================

    private PaymentRefundResponse mapRefund(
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
    // 8. CALCULATE PENDING REFUND AMOUNT
    // ==========================================

    private BigDecimal calculatePendingRefundAmount(
            List<PaymentRefund> refunds) {

        return refunds.stream()

                .filter(refund ->
                        PENDING_REFUND_STATUSES.contains(
                                refund.getRefundStatus()
                        )
                )

                .map(PaymentRefund::getAmount)

                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
                );
    }


    // ==========================================
    // 9. CALCULATE REFUNDABLE AMOUNT
    // ==========================================

    private BigDecimal calculateRefundableAmount(
            Payment payment,
            BigDecimal pendingRefundAmount) {

        if (payment.getPaymentStatus()
                != PaymentStatus.SUCCESS) {

            return BigDecimal.ZERO;
        }

        BigDecimal refundableAmount =
                payment.getPaidAmount()
                        .subtract(payment.getRefundedAmount())
                        .subtract(pendingRefundAmount);

        return refundableAmount.max(BigDecimal.ZERO);
    }


    // ==========================================
    // 10. MAP PAYMENT RESPONSE
    // ==========================================

    private PaymentResponse mapToPaymentResponse(
            Payment payment) {

        // Retrieve payment transactions

        List<PaymentTransaction> transactions =
                paymentTransactionRepository
                        .findByPaymentIdOrderByAttemptNumberAsc(
                                payment.getId()
                        );

        // Retrieve payment refunds

        List<PaymentRefund> refunds =
                paymentRefundRepository
                        .findByPaymentIdOrderByIdAsc(
                                payment.getId()
                        );

        // Calculate refund balances

        BigDecimal pendingRefundAmount =
                calculatePendingRefundAmount(refunds);

        BigDecimal refundableAmount =
                calculateRefundableAmount(
                        payment,
                        pendingRefundAmount
                );

        PaymentResponse response =
                new PaymentResponse();

        response.setId(payment.getId());

        response.setPaymentNumber(
                payment.getPaymentNumber()
        );

        response.setOrderId(
                payment.getOrder().getId()
        );

        response.setOrderNumber(
                payment.getOrder().getOrderNumber()
        );

        response.setPaymentGateway(
                payment.getPaymentGateway()
        );

        response.setPaymentMethod(
                payment.getPaymentMethod()
        );

        response.setPaymentStatus(
                payment.getPaymentStatus()
        );

        response.setAmount(payment.getAmount());

        response.setPaidAmount(
                payment.getPaidAmount()
        );

        response.setRefundedAmount(
                payment.getRefundedAmount()
        );

        response.setPendingRefundAmount(
                pendingRefundAmount
        );

        response.setRefundableAmount(
                refundableAmount
        );

        response.setCurrency(payment.getCurrency());

        response.setFailureReason(
                payment.getFailureReason()
        );

        response.setTotalAttempts(
                transactions.size()
        );

        response.setTransactions(

                transactions.stream()
                        .map(this::mapTransaction)
                        .toList()
        );

        response.setRefunds(

                refunds.stream()
                        .map(this::mapRefund)
                        .toList()
        );

        response.setPaidAt(payment.getPaidAt());

        response.setFailedAt(payment.getFailedAt());

        response.setCancelledAt(
                payment.getCancelledAt()
        );

        response.setRefundedAt(
                payment.getRefundedAt()
        );

        response.setCreatedAt(
                payment.getCreatedAt()
        );

        response.setUpdatedAt(
                payment.getUpdatedAt()
        );

        return response;
    }


    // ==========================================
    // 11. GET CUSTOMER PAYMENT HISTORY
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PageResponse<PaymentResponse> getCustomerPayments(
            String email,
            PaymentStatus paymentStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Customer customer = findCustomer(email);

        Pageable pageable =
                PaymentPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Payment> payments;

        if (paymentStatus == null) {

            payments = paymentRepository
                    .findByOrderCustomerId(
                            customer.getId(),
                            pageable
                    );

        } else {

            payments = paymentRepository
                    .findByOrderCustomerIdAndPaymentStatus(
                            customer.getId(),
                            paymentStatus,
                            pageable
                    );
        }

        return new PageResponse<>(
                payments.map(this::mapToPaymentResponse)
        );
    }


    // ==========================================
    // 12. GET CUSTOMER PAYMENT BY ID
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PaymentResponse getCustomerPaymentById(
            String email,
            Long paymentId) {

        Customer customer = findCustomer(email);

        Payment payment = findOwnedPayment(
                paymentId,
                customer.getId()
        );

        return mapToPaymentResponse(payment);
    }


    // ==========================================
    // 13. GET CUSTOMER PAYMENT BY ORDER ID
    // ==========================================

    @PreAuthorize(
            "hasRole('CUSTOMER') and #p0 == authentication.name"
    )
    public PaymentResponse getCustomerPaymentByOrderId(
            String email,
            Long orderId) {

        validateId(orderId, "order ID");

        Customer customer = findCustomer(email);

        Payment payment =
                paymentRepository
                        .findByOrderIdAndOrderCustomerId(
                                orderId,
                                customer.getId()
                        )
                        .orElseThrow(() ->
                                new PaymentNotFoundException(
                                        "Payment not found"
                                )
                        );

        return mapToPaymentResponse(payment);
    }


    // ==========================================
    // 14. GET ALL PAYMENTS - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<PaymentResponse> getAllPayments(
            PaymentStatus paymentStatus,
            int page,
            int size,
            String sortBy,
            String sortDirection) {

        Pageable pageable =
                PaymentPagination.createPageable(
                        page,
                        size,
                        sortBy,
                        sortDirection
                );

        Page<Payment> payments;

        if (paymentStatus == null) {

            payments = paymentRepository.findAll(
                    pageable
            );

        } else {

            payments = paymentRepository
                    .findByPaymentStatus(
                            paymentStatus,
                            pageable
                    );
        }

        return new PageResponse<>(
                payments.map(this::mapToPaymentResponse)
        );
    }


    // ==========================================
    // 15. GET PAYMENT BY ID - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse getPaymentById(
            Long paymentId) {

        Payment payment =
                findPaymentOrThrow(paymentId);

        return mapToPaymentResponse(payment);
    }


    // ==========================================
    // 16. GET PAYMENT BY ORDER ID - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse getPaymentByOrderId(
            Long orderId) {

        validateId(orderId, "order ID");

        Payment payment =
                paymentRepository
                        .findByOrderId(orderId)
                        .orElseThrow(() ->
                                new PaymentNotFoundException(
                                        "Payment not found"
                                )
                        );

        return mapToPaymentResponse(payment);
    }


    // ==========================================
    // 17. GET PAYMENT BY NUMBER - ADMIN
    // ==========================================

    @PreAuthorize("hasRole('ADMIN')")
    public PaymentResponse getPaymentByNumber(
            String paymentNumber) {

        if (paymentNumber == null
                || paymentNumber.isBlank()) {

            throw new IllegalArgumentException(
                    "Payment number is required"
            );
        }

        Payment payment =
                paymentRepository
                        .findByPaymentNumber(
                                paymentNumber.trim()
                        )
                        .orElseThrow(() ->
                                new PaymentNotFoundException(
                                        "Payment not found"
                                )
                        );

        return mapToPaymentResponse(payment);
    }

}