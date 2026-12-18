package com.ecommerce.exception;

public class ShipmentNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ShipmentNotFoundException(String message) {

        super(message);
    }

    public ShipmentNotFoundException(Long shipmentId) {

        super("Shipment not found with ID: " + shipmentId);
    }

    public ShipmentNotFoundException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}