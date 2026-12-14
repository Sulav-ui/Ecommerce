package com.ecommerce.exception;

public class DuplicateWishlistItemException
        extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateWishlistItemException(String message) {

        super(message);
    }

}