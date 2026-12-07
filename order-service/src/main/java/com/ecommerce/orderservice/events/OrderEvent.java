package com.ecommerce.orderservice.events;

import com.ecommerce.orderservice.models.Order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Published to "order-events". Consumers: product-service (releases stock on ORDER_CANCELLED) and
 * notification-service (emails the customer). eventId lets consumers drop duplicates, since the
 * outbox delivers at least once.
 */
public record OrderEvent(String eventId, String type, Long orderId, Long userId, String userEmail,
                         BigDecimal totalAmount, String currency, List<Item> items, String reason,
                         Instant occurredAt) {

    public static final String TOPIC = "order-events";
    public static final String ORDER_PLACED = "ORDER_PLACED";
    public static final String ORDER_CONFIRMED = "ORDER_CONFIRMED";
    public static final String ORDER_CANCELLED = "ORDER_CANCELLED";

    public record Item(Long productId, String title, int quantity, BigDecimal unitPrice) {
    }

    public static OrderEvent of(String type, Order order, String reason, Instant now) {
        List<Item> items = order.getItems().stream()
                .map(i -> new Item(i.getProductId(), i.getProductTitle(), i.getQuantity(), i.getUnitPrice()))
                .toList();
        return new OrderEvent(UUID.randomUUID().toString(), type, order.getId(), order.getUserId(),
                order.getUserEmail(), order.getTotalAmount(), order.getCurrency(), items, reason, now);
    }
}
