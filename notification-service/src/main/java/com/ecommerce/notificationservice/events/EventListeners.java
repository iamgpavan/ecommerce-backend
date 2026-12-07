package com.ecommerce.notificationservice.events;

import com.ecommerce.notificationservice.services.NotificationService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class EventListeners {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public EventListeners(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "user-events", groupId = "notification-service")
    public void onUserEvent(String payload) throws JsonProcessingException {
        notificationService.onUserEvent(objectMapper.readValue(payload, UserEvent.class));
    }

    @KafkaListener(topics = "order-events", groupId = "notification-service")
    public void onOrderEvent(String payload) throws JsonProcessingException {
        notificationService.onOrderEvent(objectMapper.readValue(payload, OrderEvent.class));
    }
}
