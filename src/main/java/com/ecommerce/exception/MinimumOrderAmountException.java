package com.ecommerce.exception;

public class MinimumOrderAmountException
        extends RuntimeException {

    public MinimumOrderAmountException(String message) {

        super(message);
    }

}