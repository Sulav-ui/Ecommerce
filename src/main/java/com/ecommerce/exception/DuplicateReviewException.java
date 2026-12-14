package com.ecommerce.exception;

public class DuplicateReviewException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateReviewException(String message) {

        super(message);
    }

}