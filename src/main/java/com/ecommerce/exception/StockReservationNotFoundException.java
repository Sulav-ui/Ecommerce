package com.ecommerce.exception;

public class StockReservationNotFoundException
        extends RuntimeException {

    public StockReservationNotFoundException(String message) {
        super(message);
    }
}