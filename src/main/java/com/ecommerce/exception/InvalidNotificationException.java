package com.ecommerce.exception;

public class InvalidNotificationException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidNotificationException(String message) {

        super(message);
    }
}