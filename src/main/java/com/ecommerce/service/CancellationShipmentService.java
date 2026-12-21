package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderCancellation;
import com.ecommerce.entity.Shipment;
import com.ecommerce.entity.ShipmentTrackingHistory;

import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.ShipmentStatus;

import com.ecommerce.exception.OrderCancellationNotAllowedException;
import com.ecommerce.exception.OrderCancellationNotFoundException;
import com.ecommerce.exception.OrderNotFoundException;

import com.ecommerce.repository.OrderCancellationRepository;
import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.ShipmentRepository;
import com.ecommerce.repository.ShipmentTrackingHistoryRepository;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class CancellationShipmentService {

    // ==========================================
    // 1. CONSTANTS
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    CancellationShipmentService.class
            );

    private static final String SYSTEM_ACTOR =
            "SYSTEM";

    private static final String CANCELLATION_REASON =
            "Shipment cancelled following paid order cancellation";

    private static final String CUSTOMER_DESCRIPTION =
            "Shipment cancelled because the order was cancelled";


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final OrderRepository orderRepository;

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final ShipmentRepository shipmentRepository;

    private final ShipmentTrackingHistoryRepository
            shipmentTrackingHistoryRepository;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationShipmentService(
            OrderRepository orderRepository,
            OrderCancellationRepository orderCancellationRepository,
            ShipmentRepository shipmentRepository,
            ShipmentTrackingHistoryRepository shipmentTrackingHistoryRepository) {

        this.orderRepository = orderRepository;

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.shipmentRepository =
                shipmentRepository;

        this.shipmentTrackingHistoryRepository =
                shipmentTrackingHistoryRepository;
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

        if (!Objects.equals(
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
                    "Cancellation is not ready for shipment cancellation"
            );
        }

        if (!cancellation.isDispatchBlocked()) {

            throw new OrderCancellationNotAllowedException(
                    "Order dispatch must be blocked"
            );
        }

        if (!cancellation.isFinanciallyReconciled()) {

            throw new OrderCancellationNotAllowedException(
                    "Cancellation refund is not financially reconciled"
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

    private void validateOrderStatus(Order order) {

        OrderStatus status =
                order.getOrderStatus();

        if (status != OrderStatus.PLACED
                && status != OrderStatus.CONFIRMED
                && status != OrderStatus.PROCESSING) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment cancellation is not allowed "
                            + "for order status: "
                            + status
            );
        }
    }


    // ==========================================
    // 9. FIND AND LOCK SHIPMENT
    // ==========================================

    private Shipment findShipmentForUpdate(
            Long orderId) {

        return shipmentRepository
                .findByOrderIdForUpdate(orderId)
                .orElse(null);
    }


    // ==========================================
    // 10. VALIDATE SHIPMENT ASSOCIATION
    // ==========================================

    private void validateShipmentAssociation(
            Shipment shipment,
            Order order) {

        if (shipment == null) {

            return;
        }

        if (shipment.getOrder() == null
                || !Objects.equals(
                        shipment.getOrder().getId(),
                        order.getId())) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment order association mismatch"
            );
        }
    }


    // ==========================================
    // 11. VALIDATE SHIPMENT ELIGIBILITY
    // ==========================================

    private void validateShipmentEligibility(
            Shipment shipment) {

        if (shipment.isDispatched()
                || shipment.getShippedAt() != null
                || shipment.getDeliveredAt() != null) {

            throw new OrderCancellationNotAllowedException(
                    "Dispatched shipments cannot be cancelled "
                            + "through paid order cancellation"
            );
        }

        ShipmentStatus status =
                shipment.getShipmentStatus();

        if (status != ShipmentStatus.PENDING
                && status != ShipmentStatus.PACKED
                && status != ShipmentStatus.CANCELLED) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment cannot be cancelled from status: "
                            + status
            );
        }
    }


    // ==========================================
    // 12. RECORD CANCELLATION TRACKING EVENT
    // ==========================================

    private void recordCancellationTrackingEvent(
            Shipment shipment,
            ShipmentStatus previousStatus,
            LocalDateTime now) {

        ShipmentTrackingHistory history =
                new ShipmentTrackingHistory();

        history.setShipment(shipment);

        history.setPreviousStatus(previousStatus);

        history.setShipmentStatus(
                ShipmentStatus.CANCELLED
        );

        history.setLocation(
                shipment.getCurrentLocation()
        );

        history.setDescription(
                CUSTOMER_DESCRIPTION
        );

        history.setCancellationReason(
                CANCELLATION_REASON
        );

        history.setDeliveryAttempt(
                shipment.getDeliveryAttempts()
        );

        history.setCustomerVisible(true);

        history.setUpdatedBy(SYSTEM_ACTOR);

        history.setEventTime(now);

        shipmentTrackingHistoryRepository.save(history);
    }


    // ==========================================
    // 13. CANCEL EXISTING SHIPMENT
    // ==========================================

    private void cancelExistingShipment(
            Shipment shipment) {

        validateShipmentEligibility(shipment);

        // Prevent duplicate shipment cancellation.

        if (shipment.getShipmentStatus()
                == ShipmentStatus.CANCELLED) {

            if (shipment.getCancelledAt() == null) {

                throw new OrderCancellationNotAllowedException(
                        "Cancelled shipment timestamp is missing"
                );
            }

            return;
        }

        ShipmentStatus previousStatus =
                shipment.getShipmentStatus();

        LocalDateTime now =
                LocalDateTime.now();

        shipment.setShipmentStatus(
                ShipmentStatus.CANCELLED
        );

        shipment.setCancellationReason(
                CANCELLATION_REASON
        );

        shipment.setCancelledAt(now);

        shipment.setLastTrackingUpdateAt(now);

        shipment.setUpdatedBy(SYSTEM_ACTOR);

        Shipment savedShipment =
                shipmentRepository.saveAndFlush(shipment);

        recordCancellationTrackingEvent(
                savedShipment,
                previousStatus,
                now
        );

        LOGGER.debug(
                "Shipment cancellation staged. Shipment ID: {}",
                shipment.getId()
        );
    }


    // ==========================================
    // 14. MARK SHIPMENT CANCELLATION COMPLETE
    // ==========================================

    private void markShipmentCancelled(
            OrderCancellation cancellation) {

        cancellation.setShipmentCancelled(true);

        orderCancellationRepository.saveAndFlush(
                cancellation
        );
    }


    // ==========================================
    // 15. VALIDATE PREVIOUS COMPLETION
    // ==========================================

    private void validatePreviousCompletion(
            Shipment shipment) {

        // No shipment was created.

        if (shipment == null) {

            return;
        }

        validateShipmentEligibility(shipment);

        if (shipment.getShipmentStatus()
                != ShipmentStatus.CANCELLED
                || shipment.getCancelledAt() == null) {

            throw new OrderCancellationNotAllowedException(
                    "Shipment cancellation record is inconsistent"
            );
        }
    }


    // ==========================================
    // 16. CANCEL SHIPMENT FOR PAID ORDER
    // ==========================================

    void cancelOrderShipment(Long cancellationId) {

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

        // 4. Lock existing shipment, if present.

        Shipment shipment =
                findShipmentForUpdate(order.getId());

        validateShipmentAssociation(
                shipment,
                order
        );

        // 5. Prevent duplicate cancellation.

        if (cancellation.isShipmentCancelled()) {

            validatePreviousCompletion(shipment);

            LOGGER.debug(
                    "Shipment cancellation already completed. "
                            + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        // 6. Validate cancellation state.

        validateCancellationState(cancellation);

        // 7. Validate order status.

        validateOrderStatus(order);

        // 8. Handle orders without shipments.

        if (shipment == null) {

            markShipmentCancelled(cancellation);

            LOGGER.debug(
                    "No shipment requires cancellation. "
                            + "Cancellation ID: {}, Order ID: {}",
                    cancellationId,
                    order.getId()
            );

            return;
        }

        // 9. Cancel existing shipment.

        cancelExistingShipment(shipment);

        // 10. Persist shipment cancellation marker.

        markShipmentCancelled(cancellation);

        LOGGER.debug(
                "Order shipment cancellation staged. "
                        + "Cancellation ID: {}, Order ID: {}",
                cancellationId,
                order.getId()
        );
    }

}