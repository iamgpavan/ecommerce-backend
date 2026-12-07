package com.ecommerce.paymentservice.services;

import com.ecommerce.paymentservice.models.OutboxEvent;
import com.ecommerce.paymentservice.repositories.OutboxEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Relays outbox rows to Kafka in creation order. A row is marked published only after Kafka
 * acknowledges it, so delivery is at-least-once; consumers de-duplicate by eventId.
 */
@Slf4j
@Component
public class OutboxPublisher {

    private static final int BATCH_SIZE = 100;

    private final OutboxEventRepository repository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;

    public OutboxPublisher(OutboxEventRepository repository, KafkaTemplate<String, String> kafkaTemplate,
                           Clock clock) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${outbox.poll-interval:1000}")
    @Transactional
    public void publishPending() {
        List<OutboxEvent> batch = repository.findUnpublished(PageRequest.of(0, BATCH_SIZE));
        for (OutboxEvent event : batch) {
            try {
                kafkaTemplate.send(event.getTopic(), event.getMessageKey(), event.getPayload())
                        .get(5, TimeUnit.SECONDS);
                event.setPublishedAt(clock.instant());
            } catch (Exception e) {
                event.setAttempts(event.getAttempts() + 1);
                log.warn("Outbox publish failed for event {} (attempt {}); will retry",
                        event.getId(), event.getAttempts(), e);
                // Stop here so later events are not sent ahead of this one.
                return;
            }
        }
    }
}
