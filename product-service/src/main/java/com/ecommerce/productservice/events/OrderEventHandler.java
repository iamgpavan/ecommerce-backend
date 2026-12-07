package com.ecommerce.productservice.events;

import com.ecommerce.productservice.dtos.StockRequestDto;
import com.ecommerce.productservice.models.ProcessedEvent;
import com.ecommerce.productservice.repositories.ProcessedEventRepository;
import com.ecommerce.productservice.services.InventoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
public class OrderEventHandler {

    private final InventoryService inventoryService;
    private final ProcessedEventRepository processedEventRepository;

    public OrderEventHandler(InventoryService inventoryService, ProcessedEventRepository processedEventRepository) {
        this.inventoryService = inventoryService;
        this.processedEventRepository = processedEventRepository;
    }

    /**
     * Releases the stock of a cancelled order. The release and the "processed" marker are written in
     * one transaction, so each event is applied exactly once even though Kafka may deliver it twice.
     */
    @Transactional
    public void handle(OrderEvent event) {
        if (!OrderEvent.ORDER_CANCELLED.equals(event.type())) {
            return;
        }
        if (processedEventRepository.existsById(event.eventId())) {
            log.info("Skipping duplicate event {}", event.eventId());
            return;
        }
        inventoryService.release(new StockRequestDto(event.items().stream()
                .map(i -> new StockRequestDto.Item(i.productId(), i.quantity()))
                .toList()));
        processedEventRepository.save(new ProcessedEvent(event.eventId(), Instant.now()));
        log.info("Released stock for cancelled order {}", event.orderId());
    }
}
