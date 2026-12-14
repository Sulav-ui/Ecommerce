package com.ecommerce.exception;

public class CustomerCouponLimitExceededException
        extends RuntimeException {

    public CustomerCouponLimitExceededException(String message) {

        super(message);
    }

}