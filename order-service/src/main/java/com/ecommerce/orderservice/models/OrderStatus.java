package com.ecommerce.orderservice.models;

/**
 * PENDING_PAYMENT -> PAID            (payment succeeded)
 * PENDING_PAYMENT -> PAYMENT_FAILED  (payment failed; stock released)
 * PENDING_PAYMENT -> CANCELLED       (customer cancelled or payment window expired; stock released)
 */
public enum OrderStatus {
    PENDING_PAYMENT, PAID, PAYMENT_FAILED, CANCELLED
}
