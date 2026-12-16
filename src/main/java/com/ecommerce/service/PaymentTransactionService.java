package com.ecommerce.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.Objects;
import java.util.Map;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;

import com.ecommerce.entity.Customer;
import com.ecommerce.entity.Order;
import com.ecommerce.entity.Payment;
import com.ecommerce.entity.PaymentTransaction;
import com.ecommerce.entity.StockReservation;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentGateway;
import com.ecommerce.enums.PaymentMethod;
import com.ecommerce.enums.PaymentStatus;
import com.ecommerce.enums.PaymentTransactionStatus;
import com.ecommerce.enums.ReservationStatus;

import com.ecommerce.exception.OrderNotFoundException;
import com.ecommerce.exception.PaymentNotFoundException;
import com.ecommerce.exception.PaymentProcessingException;
import com.ecommerce.exception.InvalidPaymentStatusException;
import com.ecommerce.exception.InvalidPaymentMethodException;
import com.ecommerce.exception.PaymentTransactionNotFoundException;

import com.ecommerce.repository.CustomerRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.PaymentRepository;
import com.ecommerce.repository.PaymentTransactionRepository;
import com.ecommerce.repository.StockReservationRepository;

import com.ecommerce.dto.PaymentInitiationResponse;
import com.ecommerce.dto.PaymentCancellationData;

import com.ecommerce.event.PaymentNotificationPublisher;

import com.stripe.model.PaymentIntent;

@Service
public class PaymentTransactionService {

    private final CustomerRepository customerRepository;

    private final OrderRepository orderRepository;

    private final PaymentRepository paymentRepository;

    private final PaymentTransactionRepository
            paymentTransactionRepository;

    private final StockReservationRepository
            stockReservationRepository;

    private final OrderService orderService;

    private final PaymentNotificationPublisher
            paymentNotificationPublisher;


    // ==========================================
    // 1. CONSTRUCTOR
    // ==========================================

    public PaymentTransactionService(
            CustomerRepository customerRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentTransactionRepository paymentTransactionRepository,
            StockReservationRepository stockReservationRepository,
            OrderService orderService,
            PaymentNotificationPublisher paymentNotificationPublisher) {

        this.customerRepository = customerRepository;

        this.orderRepository = orderRepository;

        this.paymentRepository = paymentRepository;

        this.paymentTransactionRepository =
                paymentTransactionRepository;

        this.stockReservationRepository =
                stockReservationRepository;

        this.orderService = orderService;

        this.paymentNotificationPublisher =
                paymentNotificationPublisher;
    }


    // ==========================================
    // 2. GENERATE PAYMENT NUMBER
    // ==========================================

    private String generatePaymentNumber() {

        return "PAY-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
    }


    // ==========================================
    // 3. GENERATE TRANSACTION NUMBER
    // ==========================================

    private String generateTransactionNumber() {

        return "TXN-" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase(Locale.ROOT);
    }


    // ==========================================
    // 4. GENERATE IDEMPOTENCY KEY
    // ==========================================

    private String generateIdempotencyKey() {

        return "payment-" + UUID.randomUUID();
    }


    // ==========================================
    // 5. FIND AUTHENTICATED CUSTOMER
    // ==========================================

    private Customer findCustomer(String email) {

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Customer email is required"
            );
        }

        String normalizedEmail =
                email.trim().toLowerCase(Locale.ROOT);

        Customer customer = customerRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() ->
                        new PaymentProcessingException(
                                "Customer account is unavailable"
                        )
                );

        if (!customer.isActive()) {

            throw new PaymentProcessingException(
                    "Customer account is inactive"
            );
        }

        return customer;
    }


    // ==========================================
    // 6. FIND AND LOCK CUSTOMER ORDER
    // ==========================================

    private Order findOwnedOrderForUpdate(
            Long orderId,
            Long customerId) {

        return orderRepository
                .findByIdAndCustomerIdForUpdate(
                        orderId,
                        customerId
                )
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );
    }


    // ==========================================
    // 7. VALIDATE ORDER FOR PAYMENT
    // ==========================================

    private void validateOrderForPayment(Order order) {

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidPaymentStatusException(
                    "Order is not awaiting payment"
            );
        }

        if (order.getPaymentStatus()
                != PaymentStatus.INITIATED

                && order.getPaymentStatus()
                != PaymentStatus.FAILED) {

            throw new InvalidPaymentStatusException(
                    "Order payment status is invalid"
            );
        }

        if (order.getTotalAmount() == null

                || order.getTotalAmount().compareTo(
                        new BigDecimal("0.50")) < 0

                || order.getTotalAmount().compareTo(
                        new BigDecimal("999999.99")) > 0) {

            throw new PaymentProcessingException(
                    "Order amount is outside supported payment limits"
            );
        }

        if (!"USD".equalsIgnoreCase(order.getCurrency())) {

            throw new PaymentProcessingException(
                    "Unsupported payment currency"
            );
        }

        if (order.getPaymentMethod()
                != PaymentMethod.CREDIT_CARD

                && order.getPaymentMethod()
                != PaymentMethod.DEBIT_CARD) {

            throw new InvalidPaymentMethodException(
                    "Only credit and debit cards are supported"
            );
        }
    }


    // ==========================================
    // 8. VALIDATE INVENTORY RESERVATIONS
    // ==========================================

 private void validateStockReservations(
         Order order,
         boolean enforceExpiration) {

     List<StockReservation> reservations =
             stockReservationRepository
                     .findByOrderIdForUpdate(
                             order.getId()
                     );

     if (reservations.isEmpty()) {

         throw new PaymentProcessingException(
                 "Order inventory reservations are missing"
         );
     }

     LocalDateTime currentTime =
             LocalDateTime.now();

     for (StockReservation reservation : reservations) {

         if (reservation.getReservationStatus()
                 != ReservationStatus.RESERVED) {

             throw new PaymentProcessingException(
                     "Order inventory reservation is invalid"
             );
         }

         if (reservation.getExpiresAt() == null) {

             throw new PaymentProcessingException(
                     "Inventory reservation expiration is missing"
             );
         }

         if (enforceExpiration
                 && !reservation.getExpiresAt()
                         .isAfter(currentTime)) {

             throw new PaymentProcessingException(
                     "Order inventory reservation has expired"
             );
         }
     }
 }


    // ==========================================
    // 9. CREATE PAYMENT RECORD
    // ==========================================

    private Payment createPayment(Order order) {

        Payment payment = new Payment();

        payment.setPaymentNumber(
                generatePaymentNumber()
        );

        payment.setOrder(order);

        payment.setPaymentGateway(
                PaymentGateway.STRIPE
        );

        payment.setPaymentMethod(
                order.getPaymentMethod()
        );

        payment.setPaymentStatus(
                PaymentStatus.INITIATED
        );

        payment.setAmount(
                order.getTotalAmount()
        );

        payment.setPaidAmount(
                BigDecimal.ZERO
        );

        payment.setRefundedAmount(
                BigDecimal.ZERO
        );

        payment.setCurrency(
                order.getCurrency()
        );

        return paymentRepository.saveAndFlush(payment);
    }


    // ==========================================
    // 10. CREATE PAYMENT TRANSACTION
    // ==========================================

    private PaymentTransaction createTransaction(
            Payment payment,
            int attemptNumber) {

        PaymentTransaction transaction =
                new PaymentTransaction();

        transaction.setPayment(payment);

        transaction.setTransactionNumber(
                generateTransactionNumber()
        );

        transaction.setAttemptNumber(attemptNumber);

        transaction.setIdempotencyKey(
                generateIdempotencyKey()
        );

        transaction.setTransactionStatus(
                PaymentTransactionStatus.INITIATED
        );

        transaction.setAmount(
                payment.getAmount()
        );

        transaction.setCurrency(
                payment.getCurrency()
        );

        return paymentTransactionRepository
                .saveAndFlush(transaction);
    }


    // ==========================================
    // 11. VALIDATE EXISTING PAYMENT
    // ==========================================

    private void validateExistingPayment(
            Payment payment,
            Order order) {

        if (payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED

                || payment.getPaymentStatus()
                == PaymentStatus.CANCELLED) {

            throw new InvalidPaymentStatusException(
                    "Payment cannot be initiated again"
            );
        }

        if (payment.getAmount().compareTo(
                order.getTotalAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Payment amount does not match order amount"
            );
        }

        if (!payment.getCurrency().equalsIgnoreCase(
                order.getCurrency())) {

            throw new PaymentProcessingException(
                    "Payment currency does not match order currency"
            );
        }

        if (payment.getPaymentMethod()
                != order.getPaymentMethod()) {

            throw new PaymentProcessingException(
                    "Payment method does not match order"
            );
        }
    }


    // ==========================================
    // 12. PREPARE PAYMENT
    // ==========================================

    @Transactional
    public PaymentPreparation preparePayment(
            String email,
            Long orderId) {

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid order ID"
            );
        }

        Customer customer = findCustomer(email);

        Order order = findOwnedOrderForUpdate(
                orderId,
                customer.getId()
        );

        validateOrderForPayment(order);

        Payment payment = paymentRepository
                .findByOrderIdForUpdate(order.getId())
                .orElseGet(() -> createPayment(order));

        validateExistingPayment(payment, order);

        Optional<PaymentTransaction> existingTransaction =
                paymentTransactionRepository
                        .findFirstByPaymentIdOrderByAttemptNumberDesc(
                                payment.getId()
                        );

        PaymentTransaction transaction;

        if (existingTransaction.isPresent()) {

            transaction = existingTransaction.get();

            if (transaction.getTransactionStatus()
                    == PaymentTransactionStatus.SUCCESS) {

                throw new InvalidPaymentStatusException(
                        "Payment has already succeeded"
                );
            }

            if (transaction.getTransactionStatus()
                    == PaymentTransactionStatus.CANCELLED) {

                throw new PaymentProcessingException(
                        "Previous payment attempt requires reconciliation"
                );
            }

        } else {

            transaction = createTransaction(payment, 1);
        }

        validateStockReservations(order, true);

        return new PaymentPreparation(
                order.getId(),
                order.getOrderNumber(),
                payment.getId(),
                payment.getPaymentNumber(),
                transaction.getId(),
                transaction.getTransactionNumber(),
                transaction.getAttemptNumber(),
                transaction.getIdempotencyKey(),
                transaction.getGatewayPaymentIntentId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getCreatedAt()
        );
    }


    // ==========================================
    // 13. FIND PAYMENT FOR UPDATE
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
    // 14. INTERNAL PAYMENT PREPARATION RECORD
    // ==========================================

    public record PaymentPreparation(

            Long orderId,

            String orderNumber,

            Long paymentId,

            String paymentNumber,

            Long transactionId,

            String transactionNumber,

            int attemptNumber,

            String idempotencyKey,

            String gatewayPaymentIntentId,

            BigDecimal amount,

            String currency,

            LocalDateTime transactionCreatedAt

    ) {}


    // ==========================================
    // 15. MAP STRIPE PAYMENT STATUS
    // ==========================================

    private PaymentTransactionStatus mapStripeStatus(
            String stripeStatus) {

        if (stripeStatus == null) {

            throw new PaymentProcessingException(
                    "Stripe payment status is missing"
            );
        }

        return switch (stripeStatus) {

            case "requires_payment_method",
                 "requires_confirmation" ->

                    PaymentTransactionStatus.INITIATED;

            case "requires_action" ->

                    PaymentTransactionStatus.REQUIRES_ACTION;

            case "processing",
                 "requires_capture" ->

                    PaymentTransactionStatus.PROCESSING;

            case "succeeded" ->

                    PaymentTransactionStatus.SUCCESS;

            case "canceled" ->

                    PaymentTransactionStatus.CANCELLED;

            default -> throw new PaymentProcessingException(
                    "Unsupported Stripe payment status"
            );
        };
    }


    // ==========================================
    // 16. COMPLETE PAYMENT INITIATION
    // ==========================================

    @Transactional
    public PaymentInitiationResponse completePaymentInitiation(
            PaymentPreparation preparation,
            PaymentIntent paymentIntent) {

        // 1. Validate gateway response

        if (preparation == null
                || paymentIntent == null
                || paymentIntent.getId() == null) {

            throw new PaymentProcessingException(
                    "Invalid payment gateway response"
            );
        }


        // 2. Lock order

        Order order = orderRepository
                .findByIdForUpdate(preparation.orderId())
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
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


        // 5. Validate record associations

        if (!Objects.equals(
                payment.getOrder().getId(),
                order.getId())

                || !Objects.equals(
                        transaction.getPayment().getId(),
                        payment.getId())) {

            throw new PaymentProcessingException(
                    "Invalid payment record association"
            );
        }


        // 6. Validate existing Stripe identifier

        if (transaction.getGatewayPaymentIntentId() != null

                && !transaction.getGatewayPaymentIntentId()
                        .equals(paymentIntent.getId())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }


        // 7. Save gateway identifier

     // 7. Validate gateway payment association

        validateGatewayPaymentAssociation(
                order,
                payment,
                transaction,
                paymentIntent
        );

        // Validate internal payment pricing snapshots.

        if (payment.getAmount().compareTo(
                order.getTotalAmount()) != 0

                || transaction.getAmount().compareTo(
                        payment.getAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Internal payment amount mismatch"
            );
        }

        if (!payment.getCurrency().equalsIgnoreCase(
                order.getCurrency())

                || !transaction.getCurrency().equalsIgnoreCase(
                        payment.getCurrency())) {

            throw new PaymentProcessingException(
                    "Internal payment currency mismatch"
            );
        }

        // Save verified gateway identifier.

        transaction.setGatewayPaymentIntentId(
                paymentIntent.getId()
        );
        
        PaymentTransactionStatus gatewayStatus =
                mapStripeStatus(paymentIntent.getStatus());


        // 8. Update non-terminal transaction status

        boolean terminalTransaction =

                transaction.getTransactionStatus()
                        == PaymentTransactionStatus.SUCCESS

                || transaction.getTransactionStatus()
                        == PaymentTransactionStatus.CANCELLED;

        if (!terminalTransaction) {

            transaction.setGatewayStatus(
                    paymentIntent.getStatus()
            );

            if (gatewayStatus
                    != PaymentTransactionStatus.SUCCESS

                    && gatewayStatus
                    != PaymentTransactionStatus.CANCELLED) {

                transaction.setTransactionStatus(
                        gatewayStatus
                );

                if (gatewayStatus
                        == PaymentTransactionStatus.PROCESSING

                        && transaction.getProcessingAt() == null) {

                    transaction.setProcessingAt(
                            LocalDateTime.now()
                    );
                }
            }
        }

        paymentTransactionRepository.saveAndFlush(
                transaction
        );


        // 9. Retrieve reservation expiration

        LocalDateTime reservationExpiresAt =
                stockReservationRepository
                        .findByOrderIdForUpdate(order.getId())
                        .stream()
                        .filter(reservation ->
                                reservation.getReservationStatus()
                                        == ReservationStatus.RESERVED
                        )
                        .map(StockReservation::getExpiresAt)
                        .min(LocalDateTime::compareTo)
                        .orElse(null);


        // 10. Determine whether payment can continue

        boolean reservationValid =

                reservationExpiresAt != null

                && reservationExpiresAt.isAfter(
                        LocalDateTime.now()
                );

        boolean paymentRequired =

                order.getOrderStatus()
                        == OrderStatus.PENDING_PAYMENT

                && (payment.getPaymentStatus()
                        == PaymentStatus.INITIATED

                    || payment.getPaymentStatus()
                        == PaymentStatus.FAILED)

                && reservationValid

                && !terminalTransaction

                && (gatewayStatus
                        == PaymentTransactionStatus.INITIATED

                    || gatewayStatus
                        == PaymentTransactionStatus.REQUIRES_ACTION);


        // 11. Prepare response

        PaymentInitiationResponse response =
                new PaymentInitiationResponse();

        response.setPaymentId(payment.getId());

        response.setPaymentNumber(
                payment.getPaymentNumber()
        );

        response.setOrderId(order.getId());

        response.setOrderNumber(order.getOrderNumber());

        response.setTransactionId(transaction.getId());

        response.setTransactionNumber(
                transaction.getTransactionNumber()
        );

        response.setAttemptNumber(
                transaction.getAttemptNumber()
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

        response.setTransactionStatus(
                transaction.getTransactionStatus()
        );

        response.setOrderStatus(
                order.getOrderStatus()
        );

        response.setAmount(payment.getAmount());

        response.setCurrency(payment.getCurrency());

        response.setGatewayPaymentIntentId(
                transaction.getGatewayPaymentIntentId()
        );

        response.setGatewayStatus(
                transaction.getGatewayStatus()
        );

        response.setPaymentRequired(paymentRequired);

        response.setRequiresAction(

                paymentRequired

                && gatewayStatus
                        == PaymentTransactionStatus.REQUIRES_ACTION
        );

        response.setReservationExpiresAt(
                reservationExpiresAt
        );


        // 12. Return client secret only when appropriate

        if (paymentRequired) {

            response.setClientSecret(
                    paymentIntent.getClientSecret()
            );

            response.setMessage(
                    "Payment initiated successfully"
            );

        } else {

            response.setClientSecret(null);

            if (payment.getPaymentStatus()
                    == PaymentStatus.SUCCESS) {

                response.setMessage(
                        "Payment already completed"
                );

            } else if (gatewayStatus
                    == PaymentTransactionStatus.SUCCESS) {

                response.setMessage(
                        "Payment awaiting reconciliation"
                );

            } else if (gatewayStatus
                    == PaymentTransactionStatus.PROCESSING) {

                response.setMessage(
                        "Payment is being processed"
                );

            } else if (gatewayStatus
                    == PaymentTransactionStatus.CANCELLED) {

                response.setMessage(
                        "Gateway payment has been cancelled"
                );

            } else {

                response.setMessage(
                        "Payment is no longer available"
                );
            }
        }

        return response;
    }


    // ==========================================
    // 17. VALIDATE SUCCESSFUL PAYMENT
    // ==========================================

    private void validateSuccessfulPayment(
            Order order,
            Payment payment,
            PaymentTransaction transaction,
            PaymentIntent paymentIntent) {

        if (paymentIntent == null

                || !"succeeded".equals(
                        paymentIntent.getStatus())) {

            throw new InvalidPaymentStatusException(
                    "Gateway payment has not succeeded"
            );
        }

        if (!Boolean.FALSE.equals(
                paymentIntent.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid gateway environment"
            );
        }

        if (!Objects.equals(
                transaction.getGatewayPaymentIntentId(),
                paymentIntent.getId())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }

        long expectedAmount = payment.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (paymentIntent.getAmount() == null

                || paymentIntent.getAmount() != expectedAmount

                || paymentIntent.getAmountReceived() == null

                || paymentIntent.getAmountReceived()
                        != expectedAmount) {

            throw new PaymentProcessingException(
                    "Received payment amount does not match order amount"
            );
        }

        if (!payment.getCurrency().equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new PaymentProcessingException(
                    "Payment currency mismatch"
            );
        }

        if (payment.getAmount().compareTo(
                order.getTotalAmount()) != 0

                || transaction.getAmount().compareTo(
                        payment.getAmount()) != 0) {

            throw new PaymentProcessingException(
                    "Internal payment amount mismatch"
            );
        }

        Map<String, String> metadata =
                paymentIntent.getMetadata();

        if (metadata == null

                || !order.getId().toString().equals(
                        metadata.get("orderId"))

                || !payment.getId().toString().equals(
                        metadata.get("paymentId"))

                || !transaction.getId().toString().equals(
                        metadata.get("transactionId"))) {

            throw new PaymentProcessingException(
                    "Gateway payment metadata mismatch"
            );
        }
    }


    // ==========================================
    // 18. RECONCILE SUCCESSFUL PAYMENT
    // ==========================================

    @Transactional
    public void reconcileSuccessfulPayment(
            Long orderId,
            Long paymentId,
            Long transactionId,
            PaymentIntent paymentIntent) {

        // 1. Lock order

        Order order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );


        // 2. Lock payment

        Payment payment =
                findPaymentForUpdate(paymentId);


        // 3. Lock payment transaction

        PaymentTransaction transaction =
                paymentTransactionRepository
                        .findByIdForUpdate(transactionId)
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );


        // 4. Validate record associations

        if (!Objects.equals(
                payment.getOrder().getId(),
                order.getId())

                || !Objects.equals(
                        transaction.getPayment().getId(),
                        payment.getId())) {

            throw new PaymentProcessingException(
                    "Invalid payment record association"
            );
        }


        // 5. Validate successful gateway payment

        validateSuccessfulPayment(
                order,
                payment,
                transaction,
                paymentIntent
        );


        // 6. Prevent duplicate success processing

        if (transaction.getTransactionStatus()
                == PaymentTransactionStatus.SUCCESS) {

            if (payment.getPaymentStatus()
                    == PaymentStatus.SUCCESS

                    || payment.getPaymentStatus()
                    == PaymentStatus.REFUNDED) {

                return;
            }

            throw new PaymentProcessingException(
                    "Inconsistent payment state"
            );
        }


        // 7. Prevent duplicate successful attempts

        if (payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED) {

            throw new PaymentProcessingException(
                    "Another payment attempt has already succeeded"
            );
        }


        // 8. Validate order eligibility

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidPaymentStatusException(
                    "Successful payment requires manual reconciliation"
            );
        }

        if (payment.getPaymentStatus()
                != PaymentStatus.INITIATED

                && payment.getPaymentStatus()
                != PaymentStatus.FAILED) {

            throw new InvalidPaymentStatusException(
                    "Payment status requires reconciliation"
            );
        }

        validateStockReservations(order, false);

        LocalDateTime currentTime =
                LocalDateTime.now();


        // 9. Confirm order and inventory

        orderService.confirmOrderAfterPayment(orderId);


        // 10. Update payment transaction

        transaction.setTransactionStatus(
                PaymentTransactionStatus.SUCCESS
        );

        transaction.setGatewayStatus(
                paymentIntent.getStatus()
        );

        transaction.setGatewayChargeId(
                paymentIntent.getLatestCharge()
        );

        transaction.setSucceededAt(currentTime);

        transaction.setFailureCode(null);

        transaction.setFailureReason(null);

        transaction.setFailedAt(null);

        paymentTransactionRepository.saveAndFlush(
                transaction
        );


        // 11. Update payment record

        payment.setPaymentStatus(
                PaymentStatus.SUCCESS
        );

        payment.setPaidAmount(
                payment.getAmount()
        );

        payment.setPaidAt(currentTime);

        payment.setFailureReason(null);

        payment.setFailedAt(null);

        paymentRepository.saveAndFlush(payment);


        // 12. Publish payment success notification

        paymentNotificationPublisher.publishPaymentSuccess(
                payment,
                transaction
        );
    }


    // ==========================================
    // 19. VALIDATE GATEWAY PAYMENT ASSOCIATION
    // ==========================================

    private void validateGatewayPaymentAssociation(
            Order order,
            Payment payment,
            PaymentTransaction transaction,
            PaymentIntent paymentIntent) {

        if (paymentIntent == null
                || paymentIntent.getId() == null) {

            throw new PaymentProcessingException(
                    "Invalid gateway payment response"
            );
        }

        if (!Boolean.FALSE.equals(
                paymentIntent.getLivemode())) {

            throw new PaymentProcessingException(
                    "Invalid gateway environment"
            );
        }

        if (!Objects.equals(
                payment.getOrder().getId(),
                order.getId())

                || !Objects.equals(
                        transaction.getPayment().getId(),
                        payment.getId())) {

            throw new PaymentProcessingException(
                    "Invalid payment record association"
            );
        }

        if (transaction.getGatewayPaymentIntentId() != null

                && !transaction.getGatewayPaymentIntentId()
                        .equals(paymentIntent.getId())) {

            throw new PaymentProcessingException(
                    "Gateway payment identifier mismatch"
            );
        }

        long expectedAmount = payment.getAmount()
                .movePointRight(2)
                .longValueExact();

        if (paymentIntent.getAmount() == null

                || paymentIntent.getAmount() != expectedAmount) {

            throw new PaymentProcessingException(
                    "Gateway payment amount mismatch"
            );
        }

        if (!payment.getCurrency().equalsIgnoreCase(
                paymentIntent.getCurrency())) {

            throw new PaymentProcessingException(
                    "Gateway payment currency mismatch"
            );
        }

        Map<String, String> metadata =
                paymentIntent.getMetadata();

        if (metadata == null

                || !order.getId().toString().equals(
                        metadata.get("orderId"))

                || !payment.getId().toString().equals(
                        metadata.get("paymentId"))

                || !transaction.getId().toString().equals(
                        metadata.get("transactionId"))) {

            throw new PaymentProcessingException(
                    "Gateway payment metadata mismatch"
            );
        }
    }


    // ==========================================
    // 20. RECONCILE FAILED PAYMENT
    // ==========================================

    @Transactional
    public void reconcileFailedPayment(
            Long orderId,
            Long paymentId,
            Long transactionId,
            PaymentIntent paymentIntent) {

        // 1. Lock order

        Order order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );


        // 2. Lock payment

        Payment payment =
                findPaymentForUpdate(paymentId);


        // 3. Lock payment transaction

        PaymentTransaction transaction =
                paymentTransactionRepository
                        .findByIdForUpdate(transactionId)
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );


        // 4. Validate gateway association

        validateGatewayPaymentAssociation(
                order,
                payment,
                transaction,
                paymentIntent
        );


        // 5. Prevent overwriting completed payments

        if (transaction.getTransactionStatus()
                == PaymentTransactionStatus.SUCCESS

                || transaction.getTransactionStatus()
                == PaymentTransactionStatus.CANCELLED

                || payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED

                || payment.getPaymentStatus()
                == PaymentStatus.CANCELLED) {

            return;
        }


        // 6. Validate current gateway status

        if (!"requires_payment_method".equals(
                paymentIntent.getStatus())

                || paymentIntent.getLastPaymentError() == null) {

            return;
        }

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            return;
        }

        LocalDateTime currentTime =
                LocalDateTime.now();


        // 7. Update payment transaction

        transaction.setGatewayPaymentIntentId(
                paymentIntent.getId()
        );

        transaction.setGatewayStatus(
                paymentIntent.getStatus()
        );

        transaction.setTransactionStatus(
                PaymentTransactionStatus.FAILED
        );

        transaction.setFailedAt(currentTime);

        transaction.setFailureReason(
                "Payment attempt failed"
        );

        transaction.setFailureCode(
                "PAYMENT_FAILED"
        );

        paymentTransactionRepository.saveAndFlush(
                transaction
        );


        // 8. Update payment record

        payment.setPaymentStatus(
                PaymentStatus.FAILED
        );

        payment.setFailedAt(currentTime);

        payment.setFailureReason(
                "Payment attempt failed. Please retry."
        );

        paymentRepository.saveAndFlush(payment);


        // 9. Update order payment status

        order.setPaymentStatus(
                PaymentStatus.FAILED
        );

        orderRepository.saveAndFlush(order);


        // 10. Publish payment failure notification

        paymentNotificationPublisher.publishPaymentFailure(
                payment,
                transaction
        );
    }


    // ==========================================
    // 21. RECONCILE CANCELLED PAYMENT
    // ==========================================

    @Transactional
    public void reconcileCancelledPayment(
            Long orderId,
            Long paymentId,
            Long transactionId,
            PaymentIntent paymentIntent) {

        // 1. Lock order

        Order order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );


        // 2. Lock payment

        Payment payment =
                findPaymentForUpdate(paymentId);


        // 3. Lock payment transaction

        PaymentTransaction transaction =
                paymentTransactionRepository
                        .findByIdForUpdate(transactionId)
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );


        // 4. Validate gateway association

        validateGatewayPaymentAssociation(
                order,
                payment,
                transaction,
                paymentIntent
        );


        // 5. Validate gateway cancellation

        if (!"canceled".equals(
                paymentIntent.getStatus())) {

            throw new InvalidPaymentStatusException(
                    "Gateway payment has not been cancelled"
            );
        }


        // 6. Prevent overwriting successful payments

        if (transaction.getTransactionStatus()
                == PaymentTransactionStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED) {

            throw new PaymentProcessingException(
                    "Successful payment requires reconciliation"
            );
        }


        // 7. Prevent duplicate cancellation

        if (transaction.getTransactionStatus()
                == PaymentTransactionStatus.CANCELLED

                && payment.getPaymentStatus()
                == PaymentStatus.CANCELLED) {

            orderService.cancelOrderAfterPaymentCancellation(
                    orderId,
                    "Order cancelled after gateway payment cancellation"
            );

            return;
        }

        LocalDateTime currentTime =
                LocalDateTime.now();


        // 8. Update payment transaction

        transaction.setGatewayPaymentIntentId(
                paymentIntent.getId()
        );

        transaction.setGatewayStatus(
                paymentIntent.getStatus()
        );

        transaction.setTransactionStatus(
                PaymentTransactionStatus.CANCELLED
        );

        transaction.setCancelledAt(currentTime);

        transaction.setFailureReason(
                "Gateway payment was cancelled"
        );

        paymentTransactionRepository.saveAndFlush(
                transaction
        );


        // 9. Update payment record

        payment.setPaymentStatus(
                PaymentStatus.CANCELLED
        );

        payment.setCancelledAt(currentTime);

        payment.setFailureReason(
                "Payment was cancelled"
        );

        paymentRepository.saveAndFlush(payment);


        // 10. Cancel order and release reservations

        orderService.cancelOrderAfterPaymentCancellation(
                orderId,
                "Order cancelled after gateway payment cancellation"
        );


        // 11. Publish payment cancellation notification

        paymentNotificationPublisher.publishPaymentCancellation(
                payment,
                transaction
        );
    }


    // ==========================================
    // 22. PREPARE PAYMENT CANCELLATION
    // ==========================================

    @Transactional
    public PaymentCancellationData preparePaymentCancellation(
            Long orderId) {

        // 1. Validate order ID

        if (orderId == null || orderId <= 0) {

            throw new IllegalArgumentException(
                    "Invalid order ID"
            );
        }


        // 2. Lock order

        Order order = orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Order not found"
                        )
                );


        // 3. Validate order status

        if (order.getOrderStatus()
                != OrderStatus.PENDING_PAYMENT) {

            throw new InvalidPaymentStatusException(
                    "Order is not awaiting payment"
            );
        }


        // 4. Lock payment

        Payment payment = paymentRepository
                .findByOrderIdForUpdate(orderId)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found"
                        )
                );


        // 5. Prevent cancellation of successful payments

        if (payment.getPaymentStatus()
                == PaymentStatus.SUCCESS

                || payment.getPaymentStatus()
                == PaymentStatus.REFUNDED) {

            throw new InvalidPaymentStatusException(
                    "Successful payments require refund processing"
            );
        }


        // 6. Retrieve latest payment transaction

        PaymentTransaction latestTransaction =
                paymentTransactionRepository
                        .findFirstByPaymentIdOrderByAttemptNumberDesc(
                                payment.getId()
                        )
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );


        // 7. Lock payment transaction

        PaymentTransaction transaction =
                paymentTransactionRepository
                        .findByIdForUpdate(
                                latestTransaction.getId()
                        )
                        .orElseThrow(() ->
                                new PaymentTransactionNotFoundException(
                                        "Payment transaction not found"
                                )
                        );


        // 8. Validate gateway identifier

        if (transaction.getGatewayPaymentIntentId() == null

                || transaction.getGatewayPaymentIntentId()
                        .isBlank()) {

            throw new PaymentProcessingException(
                    "Unresolved payment requires gateway reconciliation"
            );
        }


        // 9. Prevent cancellation of successful transaction

        if (transaction.getTransactionStatus()
                == PaymentTransactionStatus.SUCCESS) {

            throw new InvalidPaymentStatusException(
                    "Successful transaction cannot be cancelled"
            );
        }


        // 10. Return cancellation information

        return new PaymentCancellationData(

                order.getId(),

                payment.getId(),

                transaction.getId(),

                transaction.getGatewayPaymentIntentId(),

                "cancel-" + transaction.getIdempotencyKey()
        );
    }


    // ==========================================
    // 23. GET EXPIRED ORDERS WITH PAYMENTS
    // ==========================================

    @Transactional(readOnly = true)
    public List<Long> getExpiredOrderIdsWithPayments(
            int page,
            int batchSize) {

        if (page < 0 || batchSize <= 0 || batchSize > 100) {

            throw new IllegalArgumentException(
                    "Invalid reconciliation pagination"
            );
        }

        return stockReservationRepository
                .findExpiredOrderIdsWithPayments(

                        ReservationStatus.RESERVED,

                        LocalDateTime.now(),

                        OrderStatus.PENDING_PAYMENT,

                        Set.of(

                                PaymentStatus.INITIATED,

                                PaymentStatus.FAILED,

                                PaymentStatus.CANCELLED

                        ),

                        PageRequest.of(page, batchSize)
                );
    }

}