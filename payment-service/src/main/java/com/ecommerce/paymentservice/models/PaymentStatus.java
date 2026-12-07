package com.ecommerce.paymentservice.models;

public enum PaymentStatus {
    CREATED, SUCCEEDED, FAILED;

    public boolean isFinal() {
        return this != CREATED;
    }
}
