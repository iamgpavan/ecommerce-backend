package com.ecommerce.notificationservice.services;

import com.ecommerce.notificationservice.events.OrderEvent;
import com.ecommerce.notificationservice.events.UserEvent;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class NotificationService {

    private final EmailTemplates templates;
    private final EmailSender sender;
    private final DeduplicationService dedup;

    public NotificationService(EmailTemplates templates, EmailSender sender, DeduplicationService dedup) {
        this.templates = templates;
        this.sender = sender;
        this.dedup = dedup;
    }

    public void onUserEvent(UserEvent event) {
        send("user:" + event.type() + ":" + event.userId(), templates.forUserEvent(event));
    }

    public void onOrderEvent(OrderEvent event) {
        send("order:" + event.eventId(), templates.forOrderEvent(event));
    }

    private void send(String key, Optional<EmailMessage> message) {
        if (message.isEmpty() || !dedup.firstTime(key)) {
            return;
        }
        try {
            sender.send(message.get());
        } catch (RuntimeException e) {
            dedup.forget(key);
            throw e; // retried by the Kafka error handler, then sent to the dead-letter topic
        }
    }
}
