package com.ecommerce.orderservice.events;

import java.math.BigDecimal;
import java.time.Instant;

/** Consumed from "payment-events" (published by payment-service). */
public record PaymentEvent(String eventId, String type, String paymentId, Long orderId, BigDecimal amount,
                           String reason, Instant occurredAt) {
    public static final String TOPIC = "payment-events";
    public static final String PAYMENT_SUCCEEDED = "PAYMENT_SUCCEEDED";
    public static final String PAYMENT_FAILED = "PAYMENT_FAILED";
}
