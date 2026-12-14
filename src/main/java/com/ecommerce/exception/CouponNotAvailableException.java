package com.ecommerce.exception;

public class CouponNotAvailableException
        extends RuntimeException {

    public CouponNotAvailableException(String message) {

        super(message);
    }

}