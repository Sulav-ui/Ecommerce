package com.ecommerce.exception;

import com.ecommerce.enums.ShippingCarrier;

public class DuplicateTrackingNumberException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateTrackingNumberException(String message) {

        super(message);
    }

    public DuplicateTrackingNumberException(
            ShippingCarrier shippingCarrier,
            String trackingNumber) {

        super(
            "Tracking number " + trackingNumber
            + " is already assigned to another shipment for carrier "
            + shippingCarrier
        );
    }

    public DuplicateTrackingNumberException(
            String message,
            Throwable cause) {

        super(message, cause);
    }
}