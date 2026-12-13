package com.ecommerce.exception;

public class InvalidRefundAmountException
        extends RuntimeException {

    public InvalidRefundAmountException(String message) {
        super(message);
    }

}