package com.ecommerce.exception;

public class DuplicateOrderCancellationException
        extends RuntimeException {


    private static final long serialVersionUID = 1L;


    // ==========================================
    // 1. CUSTOM MESSAGE CONSTRUCTOR
    // ==========================================

    public DuplicateOrderCancellationException(
            String message) {

        super(message);
    }


    // ==========================================
    // 2. ORDER ID CONSTRUCTOR
    // ==========================================

    public DuplicateOrderCancellationException(
            Long orderId) {

        super(
                "A cancellation record already exists "
                + "for order ID: "
                + orderId
        );
    }


    // ==========================================
    // 3. MESSAGE AND CAUSE CONSTRUCTOR
    // ==========================================

    public DuplicateOrderCancellationException(
            String message,
            Throwable cause) {

        super(message, cause);
    }

}