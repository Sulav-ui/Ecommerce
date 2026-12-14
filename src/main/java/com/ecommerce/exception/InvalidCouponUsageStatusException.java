package com.ecommerce.exception;

public class InvalidCouponUsageStatusException
        extends RuntimeException {

    public InvalidCouponUsageStatusException(String message) {

        super(message);
    }

}