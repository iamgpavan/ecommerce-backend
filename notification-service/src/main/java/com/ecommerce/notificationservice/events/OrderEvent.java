package com.ecommerce.notificationservice.events;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OrderEvent(String eventId, String type, Long orderId, String userEmail, BigDecimal totalAmount,
                         String currency, List<Item> items, String reason) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Item(String title, int quantity, BigDecimal unitPrice) {
    }
}
