package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;

import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.PaymentStatus;

import com.ecommerce.event.OrderNotificationEvent;

import com.ecommerce.exception.OrderCancellationNotAllowedException;
import com.ecommerce.exception.OrderCancellationNotFoundException;
import com.ecommerce.exception.OrderNotFoundException;

import com.ecommerce.repository.OrderCancellationRepository;
import com.ecommerce.repository.OrderRepository;

import com.ecommerce.service.CancellationTransactionService.CancellationPreparation;

@Service
public class CancellationFinalizationService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    CancellationFinalizationService.class
            );

    private static final String DEFAULT_CANCELLATION_REASON =
            "Paid order cancellation completed following refund";


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final OrderRepository orderRepository;

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final CancellationTransactionService
            cancellationTransactionService;

    private final CancellationInventoryService
            cancellationInventoryService;

    private final CancellationShipmentService
            cancellationShipmentService;

    private final ApplicationEventPublisher
            eventPublisher;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationFinalizationService(
            OrderRepository orderRepository,
            OrderCancellationRepository orderCancellationRepository,
            CancellationTransactionService cancellationTransactionService,
            CancellationInventoryService cancellationInventoryService,
            CancellationShipmentService cancellationShipmentService,
            ApplicationEventPublisher eventPublisher) {

        this.orderRepository =
                orderRepository;

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.cancellationTransactionService =
                cancellationTransactionService;

        this.cancellationInventoryService =
                cancellationInventoryService;

        this.cancellationShipmentService =
                cancellationShipmentService;

        this.eventPublisher =
                eventPublisher;
    }


    // ==========================================
    // 4. VALIDATE CANCELLATION ID
    // ==========================================

    private void validateCancellationId(
            Long cancellationId) {

        if (cancellationId == null
                || cancellationId <= 0) {

            throw new IllegalArgumentException(
                    "Valid cancellation ID is required"
            );
        }
    }


    // ==========================================
    // 5. FIND AND LOCK ORDER
    // ==========================================

    private Order findOrderForUpdate(
            Long cancellationId) {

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

        return orderRepository
                .findByIdForUpdate(orderId)
                .orElseThrow(() ->
                        new OrderNotFoundException(
                                "Cancellation order not found"
                        )
                );
    }


    // ==========================================
    // 6. FIND AND LOCK CANCELLATION
    // ==========================================

    private OrderCancellation findCancellationForUpdate(
            Long cancellationId,
            Order order) {

        OrderCancellation cancellation =
                orderCancellationRepository
                        .findByIdForUpdate(cancellationId)
                        .orElseThrow(() ->
                                new OrderCancellationNotFoundException(
                                        cancellationId
                                )
                        );

        if (cancellation.getOrder() == null
                || !Objects.equals(
                        cancellation.getOrder().getId(),
                        order.getId())) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation order association mismatch"
            );
        }

        return cancellation;
    }


    // ==========================================
    // 7. VALIDATE CANCELLATION STATE
    // ==========================================

    private void validateCancellationState(
            OrderCancellation cancellation) {

        if (cancellation.isManualReviewRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires manual review"
            );
        }

        if (cancellation.getCancellationStatus()
                != OrderCancellationStatus.PROCESSING) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation must be in PROCESSING status "
                            + "before finalization"
            );
        }

        if (!cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Order dispatch protection is missing"
            );
        }

        if (!cancellation.isFinanciallyReconciled()) {

            throw new OrderCancellationNotAllowedException(
                    "Financial reconciliation must be completed "
                            + "before cancellation finalization"
            );
        }

        if (cancellation.getOriginalPaidAmount() == null
                || cancellation.getOriginalPaidAmount()
                        .signum() <= 0) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation does not reference a paid order"
            );
        }
    }


    // ==========================================
    // 8. VALIDATE ORDER STATUS
    // ==========================================

    private void validateOrderStatus(
            Order order) {

        OrderStatus status =
                order.getOrderStatus();

        if (status != OrderStatus.PLACED
                && status != OrderStatus.CONFIRMED
                && status != OrderStatus.PROCESSING) {

            throw new OrderCancellationNotAllowedException(
                    "Order cannot be cancelled from status: "
                            + status
            );
        }
    }


    // ==========================================
    // 9. VALIDATE COMPLETED CANCELLATION
    // ==========================================

    private void validateCompletedCancellation(
            OrderCancellation cancellation,
            Order order) {

        if (order.getOrderStatus()
                != OrderStatus.CANCELLED) {

            throw new OrderCancellationNotAllowedException(
                    "Completed cancellation has inconsistent order status"
            );
        }

        if (order.getPaymentStatus()
                != PaymentStatus.REFUNDED) {

            throw new OrderCancellationNotAllowedException(
                    "Completed cancellation has inconsistent payment status"
            );
        }

        if (!cancellation.isFinanciallyReconciled()) {

            throw new OrderCancellationNotAllowedException(
                    "Completed cancellation is not financially reconciled"
            );
        }

        if (!cancellation.isInventoryRestored()) {

            throw new OrderCancellationNotAllowedException(
                    "Completed cancellation has unrestored inventory"
            );
        }

        if (!cancellation.isShipmentCancelled()) {

            throw new OrderCancellationNotAllowedException(
                    "Completed cancellation has incomplete shipment cancellation"
            );
        }

        if (order.getCancelledAt() == null) {

            throw new OrderCancellationNotAllowedException(
                    "Order cancellation timestamp is missing"
            );
        }

        if (cancellation.getCompletedAt() == null) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation completion timestamp is missing"
            );
        }
    }


    // ==========================================
    // 10. VALIDATE FINALIZATION REQUIREMENTS
    // ==========================================

    private void validateFinalizationRequirements(
            OrderCancellation cancellation) {

        if (!cancellation.isFinanciallyReconciled()) {

            throw new OrderCancellationNotAllowedException(
                    "Financial reconciliation is incomplete"
            );
        }

        if (!cancellation.isInventoryRestored()) {

            throw new OrderCancellationNotAllowedException(
                    "Inventory restoration is incomplete"
            );
        }

        if (!cancellation.isShipmentCancelled()) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment cancellation is incomplete"
            );
        }

        if (cancellation.isManualReviewRequired()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation requires manual review"
            );
        }

        if (!cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Order dispatch protection is missing"
            );
        }
    }


    // ==========================================
    // 11. BUILD ORDER CANCELLATION REASON
    // ==========================================

    private String buildCancellationReason(
            OrderCancellation cancellation) {

        if (cancellation.getCancellationReason() == null) {

            return DEFAULT_CANCELLATION_REASON;
        }

        return "Paid order cancellation: "
                + cancellation.getCancellationReason()
                        .name()
                        .replace('_', ' ');
    }


    // ==========================================
    // 12. MARK ORDER AS CANCELLED
    // ==========================================

    private void markOrderCancelled(
            Order order,
            OrderCancellation cancellation,
            LocalDateTime now) {

        validateOrderStatus(order);

        order.setOrderStatus(
                OrderStatus.CANCELLED
        );

        order.setPaymentStatus(
                PaymentStatus.REFUNDED
        );

        order.setCancellationReason(
                buildCancellationReason(cancellation)
        );

        order.setCancelledAt(now);

        orderRepository.saveAndFlush(order);
    }


    // ==========================================
    // 13. MARK CANCELLATION COMPLETED
    // ==========================================

    private void markCancellationCompleted(
            OrderCancellation cancellation,
            LocalDateTime now) {

        validateFinalizationRequirements(
                cancellation
        );

        cancellation.setCancellationStatus(
                OrderCancellationStatus.COMPLETED
        );

        cancellation.setCompletedAt(now);

        cancellation.setLastReconciledAt(now);

        // Cancelled orders must never be dispatched.

        cancellation.setDispatchBlocked(true);

        // Prevent future retry attempts.

        cancellation.setNextRetryAt(null);

        cancellation.setManualReviewRequired(false);

        // Clear active failure information.

        cancellation.setFailureCode(null);

        cancellation.setFailureReason(null);

        orderCancellationRepository.saveAndFlush(
                cancellation
        );
    }


    // ==========================================
    // 14. PUBLISH ORDER CANCELLATION EVENT
    // ==========================================

    private void publishCancellationNotification(
            Order order) {

        eventPublisher.publishEvent(
                new OrderNotificationEvent(
                        order.getCustomer().getId(),
                        order.getId(),
                        order.getOrderNumber(),
                        OrderStatus.CANCELLED
                )
        );
    }


    // ==========================================
    // 15. FINALIZE PAID ORDER CANCELLATION
    // ==========================================

    @Transactional
    public CancellationPreparation finalizeCancellation(
            Long cancellationId) {

        // 1. Validate cancellation ID.

        validateCancellationId(cancellationId);

        // 2. Lock order first.

        Order order =
                findOrderForUpdate(cancellationId);

        // 3. Lock cancellation record.

        OrderCancellation cancellation =
                findCancellationForUpdate(
                        cancellationId,
                        order
                );

        // 4. Handle previously completed cancellation.

        if (cancellation.isCompleted()) {

            validateCompletedCancellation(
                    cancellation,
                    order
            );

            LOGGER.debug(
                    "Order cancellation already completed. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return cancellationTransactionService
                    .getPreparation(cancellationId);
        }

        // 5. Validate cancellation state.

        validateCancellationState(cancellation);

        // 6. Validate order status.

        validateOrderStatus(order);

        // 7. Verify financial completion.

        cancellationTransactionService
                .verifyFinancialCompletion(
                        cancellationId
                );

        // 8. Automatically cancel the shipment.

        cancellationShipmentService
                .cancelOrderShipment(
                        cancellationId
                );

        // 9. Restore purchased inventory.

        cancellationInventoryService
                .restoreCancelledOrderInventory(
                        cancellationId
                );

        // 10. Validate all completion requirements.

        validateFinalizationRequirements(
                cancellation
        );

        LocalDateTime now =
                LocalDateTime.now();

        // 11. Mark order as CANCELLED.

        markOrderCancelled(
                order,
                cancellation,
                now
        );

        // 12. Mark cancellation as COMPLETED.

        markCancellationCompleted(
                cancellation,
                now
        );

        // 13. Validate final persisted state.

        validateCompletedCancellation(
                cancellation,
                order
        );

        // 14. Publish order cancellation notification.

        publishCancellationNotification(order);

        LOGGER.debug(
                "Paid order cancellation finalization staged. "
                        + "Cancellation ID: {}, Order ID: {}",
                cancellationId,
                order.getId()
        );

        // 15. Return updated cancellation snapshot.

        return cancellationTransactionService
                .getPreparation(cancellationId);
    }

}