package com.ecommerce.exception;

import com.ecommerce.enums.OrderStatus;
import com.ecommerce.enums.ShipmentStatus;

public class OrderCancellationNotAllowedException
        extends RuntimeException {


    private static final long serialVersionUID = 1L;


    // ==========================================
    // 1. CUSTOM MESSAGE CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotAllowedException(
            String message) {

        super(message);
    }


    // ==========================================
    // 2. ORDER STATUS CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotAllowedException(
            Long orderId,
            OrderStatus orderStatus) {

        super(
                "Order " + orderId
                + " cannot be cancelled in status: "
                + orderStatus
        );
    }


    // ==========================================
    // 3. SHIPMENT STATUS CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotAllowedException(
            Long orderId,
            ShipmentStatus shipmentStatus) {

        super(
                "Order " + orderId
                + " cannot be cancelled because "
                + "the shipment is in status: "
                + shipmentStatus
        );
    }


    // ==========================================
    // 4. MESSAGE AND CAUSE CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotAllowedException(
            String message,
            Throwable cause) {

        super(message, cause);
    }

}