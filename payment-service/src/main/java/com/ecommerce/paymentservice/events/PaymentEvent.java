package com.ecommerce.paymentservice.events;

import com.ecommerce.paymentservice.models.Payment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Published to "payment-events"; order-service marks the order PAID or PAYMENT_FAILED. */
public record PaymentEvent(String eventId, String type, String paymentId, Long orderId, BigDecimal amount,
                           String reason, Instant occurredAt) {
    public static final String TOPIC = "payment-events";
    public static final String PAYMENT_SUCCEEDED = "PAYMENT_SUCCEEDED";
    public static final String PAYMENT_FAILED = "PAYMENT_FAILED";

    public static PaymentEvent of(String type, Payment payment, Instant now) {
        return new PaymentEvent(UUID.randomUUID().toString(), type, String.valueOf(payment.getId()),
                payment.getOrderId(), payment.getAmount(), payment.getFailureReason(), now);
    }
}
