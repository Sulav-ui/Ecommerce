package com.ecommerce.exception;

public class InvalidWebhookSignatureException
        extends RuntimeException {

    public InvalidWebhookSignatureException(String message) {
        super(message);
    }

}