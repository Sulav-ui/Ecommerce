package com.ecommerce.exception;

public class WishlistItemNotFoundException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public WishlistItemNotFoundException(String message) {

        super(message);
    }

}