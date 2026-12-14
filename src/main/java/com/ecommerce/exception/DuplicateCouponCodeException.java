package com.ecommerce.exception;

public class DuplicateCouponCodeException
        extends RuntimeException {

    public DuplicateCouponCodeException(String message) {

        super(message);
    }

}