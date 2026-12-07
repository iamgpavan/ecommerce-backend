package com.ecommerce.orderservice.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;

@Slf4j
@Component
public class OrderExpiryJob {

    private final OrderService orderService;
    private final Clock clock;
    private final Duration paymentWindow;

    public OrderExpiryJob(OrderService orderService, Clock clock,
                          @Value("${orders.payment-window:30m}") Duration paymentWindow) {
        this.orderService = orderService;
        this.clock = clock;
        this.paymentWindow = paymentWindow;
    }

    @Scheduled(fixedDelayString = "${orders.expiry-check-interval:60000}")
    public void expireUnpaidOrders() {
        int expired = orderService.expireUnpaid(clock.instant().minus(paymentWindow));
        if (expired > 0) {
            log.info("Cancelled {} unpaid orders", expired);
        }
    }
}
