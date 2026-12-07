package com.ecommerce.userservice.events;

import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends the event only after the signup transaction commits, so consumers never hear about a user
 * that was rolled back. A failed send is logged and does not fail the signup (the welcome email is
 * best-effort); see the report's limitations section for the transactional-outbox alternative.
 */
@Slf4j
@Component
public class UserEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public UserEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @TransactionalEventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        kafkaTemplate.send(UserRegisteredEvent.TOPIC, String.valueOf(event.userId()), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) {
                        log.warn("Could not publish {} for user {}", event.type(), event.userId(), ex);
                    }
                });
    }
}
