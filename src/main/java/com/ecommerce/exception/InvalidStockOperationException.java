package com.ecommerce.exception;

public class InvalidStockOperationException
        extends RuntimeException {

    public InvalidStockOperationException(String message) {

        super(message);
    }
}