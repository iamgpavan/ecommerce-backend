package com.ecommerce.paymentservice.exceptions;

public class PaymentNotFoundException extends RuntimeException {
    public PaymentNotFoundException(String what) {
        super("Payment not found: " + what);
    }
}
