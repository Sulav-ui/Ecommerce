package com.ecommerce.exception;

public class DuplicateShipmentException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateShipmentException(String message) {

        super(message);
    }

    public DuplicateShipmentException(Long orderId) {

        super("A shipment already exists for order ID: " + orderId);
    }

    public DuplicateShipmentException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}