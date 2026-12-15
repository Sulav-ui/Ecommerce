package com.ecommerce.exception;

public class InvalidNotificationStatusException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidNotificationStatusException(String message) {

        super(message);
    }
}