package com.ecommerce.productservice.events;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderEventListener {

    private final OrderEventHandler handler;

    public OrderEventListener(OrderEventHandler handler) {
        this.handler = handler;
    }

    @KafkaListener(topics = OrderEvent.TOPIC, groupId = "product-service")
    public void onOrderEvent(OrderEvent event) {
        handler.handle(event);
    }
}
