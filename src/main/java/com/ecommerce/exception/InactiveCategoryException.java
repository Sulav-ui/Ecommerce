package com.ecommerce.exception;

public class InactiveCategoryException extends RuntimeException {

    public InactiveCategoryException(String message) {
        super(message);
    }
}