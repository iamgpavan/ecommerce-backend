package com.ecommerce.orderservice.exceptions;

import com.ecommerce.orderservice.models.OrderStatus;

public class InvalidOrderStateException extends RuntimeException {
    public InvalidOrderStateException(Long id, OrderStatus status) {
        super("Order " + id + " cannot be changed in status " + status);
    }
}
