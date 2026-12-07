package com.ecommerce.orderservice.events;

import com.ecommerce.orderservice.services.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PaymentEventListener {

    private final OrderService orderService;

    public PaymentEventListener(OrderService orderService) {
        this.orderService = orderService;
    }

    @KafkaListener(topics = PaymentEvent.TOPIC, groupId = "order-service")
    public void onPaymentEvent(PaymentEvent event) {
        log.info("Received {} for order {}", event.type(), event.orderId());
        switch (event.type()) {
            case PaymentEvent.PAYMENT_SUCCEEDED -> orderService.markPaid(event.orderId(), event.paymentId());
            case PaymentEvent.PAYMENT_FAILED -> orderService.markPaymentFailed(event.orderId(), event.reason());
            default -> log.warn("Ignoring unknown payment event type {}", event.type());
        }
    }
}
