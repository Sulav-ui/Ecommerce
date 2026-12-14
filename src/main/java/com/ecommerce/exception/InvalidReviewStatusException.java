package com.ecommerce.exception;

public class InvalidReviewStatusException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidReviewStatusException(String message) {

        super(message);
    }

}