package com.ecommerce.orderservice.exceptions;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long productId) {
        super(productId == null ? "A product in the cart no longer exists" : "Product not found: " + productId);
    }
}
