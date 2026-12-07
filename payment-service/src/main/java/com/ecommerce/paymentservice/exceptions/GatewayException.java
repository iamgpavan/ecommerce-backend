package com.ecommerce.paymentservice.exceptions;

public class GatewayException extends RuntimeException {
    public GatewayException(String message, Throwable cause) {
        super(message, cause);
    }
}
