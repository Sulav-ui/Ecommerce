package com.ecommerce.exception;

import com.ecommerce.enums.ShipmentStatus;

public class InvalidShipmentStatusException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidShipmentStatusException(String message) {

        super(message);
    }

    public InvalidShipmentStatusException(
            ShipmentStatus currentStatus,
            ShipmentStatus requestedStatus) {

        super(
            "Invalid shipment status transition from "
            + currentStatus
            + " to "
            + requestedStatus
        );
    }

    public InvalidShipmentStatusException(
            Long shipmentId,
            ShipmentStatus currentStatus,
            ShipmentStatus requestedStatus) {

        super(
            "Invalid status transition for shipment ID "
            + shipmentId
            + ": "
            + currentStatus
            + " to "
            + requestedStatus
        );
    }

    public InvalidShipmentStatusException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}