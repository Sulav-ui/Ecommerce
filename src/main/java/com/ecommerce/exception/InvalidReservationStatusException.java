package com.ecommerce.exception;

public class InvalidReservationStatusException
        extends RuntimeException {

    public InvalidReservationStatusException(String message) {
        super(message);
    }
}