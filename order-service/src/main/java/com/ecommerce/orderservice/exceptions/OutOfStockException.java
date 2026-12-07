package com.ecommerce.orderservice.exceptions;

public class OutOfStockException extends RuntimeException {
    public OutOfStockException() {
        super("One or more items in the cart are out of stock");
    }
}
