package com.ecommerce.productservice.events;

import java.time.Instant;
import java.util.List;

/** Subset of order-service's event that this service needs. Unknown JSON fields are ignored. */
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEvent(String eventId, String type, Long orderId, List<Item> items, Instant occurredAt) {
    public static final String TOPIC = "order-events";
    public static final String ORDER_CANCELLED = "ORDER_CANCELLED";

    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(Long productId, int quantity) {
    }
}
