package com.ecommerce.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.ecommerce.entity.Order;
import com.ecommerce.entity.OrderItem;
import com.ecommerce.entity.OrderCancellation;
import com.ecommerce.entity.StockReservation;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.OrderCancellationStatus;
import com.ecommerce.enums.ReservationStatus;

import com.ecommerce.exception.InvalidStockOperationException;
import com.ecommerce.exception.OrderCancellationNotFoundException;
import com.ecommerce.exception.OrderCancellationNotAllowedException;
import com.ecommerce.exception.OrderNotFoundException;

import com.ecommerce.repository.OrderRepository;
import com.ecommerce.repository.OrderItemRepository;
import com.ecommerce.repository.OrderCancellationRepository;
import com.ecommerce.repository.StockReservationRepository;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class CancellationInventoryService {

    // ==========================================
    // 1. LOGGER
    // ==========================================

    private static final Logger LOGGER =
            LoggerFactory.getLogger(
                    CancellationInventoryService.class
            );


    // ==========================================
    // 2. DEPENDENCIES
    // ==========================================

    private final OrderRepository orderRepository;

    private final OrderItemRepository orderItemRepository;

    private final OrderCancellationRepository
            orderCancellationRepository;

    private final StockReservationRepository
            stockReservationRepository;

    private final InventoryService inventoryService;


    // ==========================================
    // 3. CONSTRUCTOR
    // ==========================================

    public CancellationInventoryService(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderCancellationRepository
                    orderCancellationRepository,
            StockReservationRepository
                    stockReservationRepository,
            InventoryService inventoryService) {

        this.orderRepository = orderRepository;

        this.orderItemRepository = orderItemRepository;

        this.orderCancellationRepository =
                orderCancellationRepository;

        this.stockReservationRepository =
                stockReservationRepository;

        this.inventoryService = inventoryService;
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
                                        "Cancellation not found"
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
                                        "Cancellation not found"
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
                    "Cancellation is not ready for inventory restoration"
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
                    "Inventory cannot be restored for order status: "
                    + status
            );
        }
    }


    // ==========================================
    // 9. GET ORDER ITEMS
    // ==========================================

    private List<OrderItem> getOrderItems(
            Long orderId) {

        List<OrderItem> orderItems =
                orderItemRepository
                        .findByOrderIdOrderByIdAsc(
                                orderId
                        );

        if (orderItems.isEmpty()) {

            throw new InvalidStockOperationException(
                    "Cancellation order contains no items"
            );
        }

        return orderItems;
    }


    // ==========================================
    // 10. GET CONFIRMED STOCK RESERVATIONS
    // ==========================================

    private List<StockReservation> getStockReservations(
            Long orderId) {

        List<StockReservation> reservations =
                stockReservationRepository
                        .findByOrderIdForUpdate(orderId);

        if (reservations.isEmpty()) {

            throw new InvalidStockOperationException(
                    "Order stock reservations are missing"
            );
        }

        return reservations;
    }


    // ==========================================
    // 11. MAP RESERVATIONS BY ORDER ITEM
    // ==========================================

    private Map<Long, StockReservation>
            mapReservationsByOrderItem(
                    List<StockReservation> reservations,
                    Long orderId) {

        Map<Long, StockReservation> reservationMap =
                new HashMap<>();

        for (StockReservation reservation
                : reservations) {

            if (reservation.getOrderItem() == null) {

                throw new InvalidStockOperationException(
                        "Stock reservation order item is missing"
                );
            }

            OrderItem orderItem =
                    reservation.getOrderItem();

            if (!Objects.equals(
                    orderItem.getOrder().getId(),
                    orderId)) {

                throw new InvalidStockOperationException(
                        "Stock reservation order mismatch"
                );
            }

            Long orderItemId =
                    orderItem.getId();

            if (orderItemId == null) {

                throw new InvalidStockOperationException(
                        "Stock reservation order item ID is missing"
                );
            }

            StockReservation previous =
                    reservationMap.putIfAbsent(
                            orderItemId,
                            reservation
                    );

            if (previous != null) {

                throw new InvalidStockOperationException(
                        "Duplicate stock reservation for order item: "
                        + orderItemId
                );
            }
        }

        return reservationMap;
    }


    // ==========================================
    // 12. VALIDATE ORDER ITEM
    // ==========================================

    private void validateOrderItem(
            OrderItem orderItem,
            Long orderId) {

        if (orderItem.getId() == null) {

            throw new InvalidStockOperationException(
                    "Order item ID is missing"
            );
        }

        if (!Objects.equals(
                orderItem.getOrder().getId(),
                orderId)) {

            throw new InvalidStockOperationException(
                    "Order item association mismatch"
            );
        }

        if (orderItem.getProduct() == null
                || orderItem.getProduct().getId() == null) {

            throw new InvalidStockOperationException(
                    "Order item product is missing"
            );
        }

        if (orderItem.getQuantity() <= 0) {

            throw new InvalidStockOperationException(
                    "Order item quantity must be positive"
            );
        }
    }


    // ==========================================
    // 13. VALIDATE CONFIRMED RESERVATION
    // ==========================================

    private void validateConfirmedReservation(
            OrderItem orderItem,
            StockReservation reservation) {

        if (reservation == null) {

            throw new InvalidStockOperationException(
                    "Stock reservation not found for order item: "
                    + orderItem.getId()
            );
        }

        if (reservation.getReservationStatus()
                != ReservationStatus.CONFIRMED) {

            throw new InvalidStockOperationException(
                    "Only confirmed stock reservations "
                    + "can be restored"
            );
        }

        if (reservation.getConfirmedAt() == null) {

            throw new InvalidStockOperationException(
                    "Stock reservation confirmation date is missing"
            );
        }

        if (reservation.getReleasedAt() != null) {

            throw new InvalidStockOperationException(
                    "Released stock reservation cannot be restored"
            );
        }

        if (reservation.getQuantity() <= 0) {

            throw new InvalidStockOperationException(
                    "Stock reservation quantity must be positive"
            );
        }

        if (reservation.getQuantity()
                != orderItem.getQuantity()) {

            throw new InvalidStockOperationException(
                    "Confirmed stock quantity does not match "
                    + "the purchased quantity"
            );
        }
    }


    // ==========================================
    // 14. BUILD INVENTORY RESTORATION PLAN
    // ==========================================

    private Map<Long, Integer> buildRestorationPlan(
            Long orderId,
            List<OrderItem> orderItems,
            List<StockReservation> reservations) {

        Map<Long, StockReservation> reservationMap =
                mapReservationsByOrderItem(
                        reservations,
                        orderId
                );

        if (reservationMap.size()
                != orderItems.size()) {

            throw new InvalidStockOperationException(
                    "Order item and stock reservation counts do not match"
            );
        }

        // TreeMap ensures products are processed
        // in ascending product ID order.

        Map<Long, Integer> restorationPlan =
                new TreeMap<>();

        for (OrderItem orderItem : orderItems) {

            validateOrderItem(
                    orderItem,
                    orderId
            );

            StockReservation reservation =
                    reservationMap.remove(
                            orderItem.getId()
                    );

            validateConfirmedReservation(
                    orderItem,
                    reservation
            );

            Long productId =
                    orderItem.getProduct().getId();

            int quantity =
                    orderItem.getQuantity();

            int existingQuantity =
                    restorationPlan.getOrDefault(
                            productId,
                            0
                    );

            if (quantity > Integer.MAX_VALUE
                    - existingQuantity) {

                throw new InvalidStockOperationException(
                        "Inventory restoration quantity exceeds limit"
                );
            }

            restorationPlan.put(
                    productId,
                    existingQuantity + quantity
            );
        }

        if (!reservationMap.isEmpty()) {

            throw new InvalidStockOperationException(
                    "Unexpected stock reservations found"
            );
        }

        if (restorationPlan.isEmpty()) {

            throw new InvalidStockOperationException(
                    "Inventory restoration plan is empty"
            );
        }

        return restorationPlan;
    }


    // ==========================================
    // 15. EXECUTE INVENTORY RESTORATION
    // ==========================================

    private void executeRestoration(
            Map<Long, Integer> restorationPlan) {

        for (Map.Entry<Long, Integer> entry
                : restorationPlan.entrySet()) {

            Long productId =
                    entry.getKey();

            int quantity =
                    entry.getValue();

            inventoryService.restorePurchasedStock(
                    productId,
                    quantity
            );

            LOGGER.debug(
                    "Inventory restoration staged. "
                    + "Product ID: {}, Quantity: {}",
                    productId,
                    quantity
            );
        }
    }


    // ==========================================
    // 16. MARK INVENTORY AS RESTORED
    // ==========================================

    private void markInventoryRestored(
            OrderCancellation cancellation) {

        cancellation.setInventoryRestored(true);

        cancellation.setInventoryRestoredAt(
                LocalDateTime.now()
        );

        orderCancellationRepository.saveAndFlush(
                cancellation
        );
    }


    // ==========================================
    // 17. RESTORE CANCELLED ORDER INVENTORY
    // ==========================================

    void restoreCancelledOrderInventory(
            Long cancellationId) {

        // 1. Validate cancellation ID

        validateCancellationId(cancellationId);

        // 2. Lock order first

        Order order =
                findOrderForUpdate(cancellationId);

        // 3. Lock cancellation

        OrderCancellation cancellation =
                findCancellationForUpdate(
                        cancellationId,
                        order
                );

        // 4. Prevent duplicate restoration

        if (cancellation.isInventoryRestored()) {

            if (cancellation.getInventoryRestoredAt()
                    == null) {

                throw new InvalidStockOperationException(
                        "Inventory restoration timestamp is missing"
                );
            }

            LOGGER.debug(
                    "Inventory already restored. "
                    + "Cancellation ID: {}",
                    cancellationId
            );

            return;
        }

        // 5. Validate cancellation state

        validateCancellationState(cancellation);

        // 6. Validate order status

        validateOrderStatus(order);

        // 7. Retrieve original purchased items

        List<OrderItem> orderItems =
                getOrderItems(order.getId());

        // 8. Retrieve and lock stock reservations

        List<StockReservation> reservations =
                getStockReservations(order.getId());

        // 9. Validate all items and prepare quantities

        Map<Long, Integer> restorationPlan =
                buildRestorationPlan(
                        order.getId(),
                        orderItems,
                        reservations
                );

        // 10. Restore purchased stock

        executeRestoration(restorationPlan);

        // 11. Persist restoration marker

        markInventoryRestored(cancellation);

        LOGGER.debug(
                "Cancellation inventory restoration staged. "
                + "Cancellation ID: {}, Order ID: {}, Products: {}",
                cancellationId,
                order.getId(),
                restorationPlan.size()
        );
    }

}