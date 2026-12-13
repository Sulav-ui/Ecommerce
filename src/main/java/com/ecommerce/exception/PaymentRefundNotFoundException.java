package com.ecommerce.exception;

public class PaymentRefundNotFoundException
        extends RuntimeException {

    public PaymentRefundNotFoundException(String message) {
        super(message);
    }

}