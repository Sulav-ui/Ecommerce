package com.ecommerce.exception;

public class CouponExpiredException
        extends RuntimeException {

    public CouponExpiredException(String message) {

        super(message);
    }

}