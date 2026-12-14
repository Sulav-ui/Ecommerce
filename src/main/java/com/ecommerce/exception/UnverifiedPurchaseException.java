package com.ecommerce.exception;

public class UnverifiedPurchaseException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public UnverifiedPurchaseException(String message) {

        super(message);
    }

}