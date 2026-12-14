package com.ecommerce.exception;

public class CouponUsageNotFoundException
        extends RuntimeException {

    public CouponUsageNotFoundException(String message) {

        super(message);
    }

}