package com.ecommerce.exception;

public class OrderCancellationNotFoundException
        extends RuntimeException {


    private static final long serialVersionUID = 1L;


    // ==========================================
    // 1. CUSTOM MESSAGE CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotFoundException(
            String message) {

        super(message);
    }


    // ==========================================
    // 2. CANCELLATION ID CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotFoundException(
            Long cancellationId) {

        super(
                "Order cancellation not found with ID: "
                + cancellationId
        );
    }


    // ==========================================
    // 3. MESSAGE AND CAUSE CONSTRUCTOR
    // ==========================================

    public OrderCancellationNotFoundException(
            String message,
            Throwable cause) {

        super(message, cause);
    }

}