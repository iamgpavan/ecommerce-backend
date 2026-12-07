package com.ecommerce.paymentservice.services;

import com.ecommerce.paymentservice.dtos.CreatePaymentRequestDto;
import com.ecommerce.paymentservice.dtos.PaymentDto;
import com.ecommerce.paymentservice.events.PaymentEvent;
import com.ecommerce.paymentservice.exceptions.GatewayException;
import com.ecommerce.paymentservice.exceptions.PaymentNotFoundException;
import com.ecommerce.paymentservice.gateways.PaymentGateway;
import com.ecommerce.paymentservice.gateways.PaymentGatewayRegistry;
import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.ecommerce.paymentservice.repositories.PaymentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.Map;

@Slf4j
@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentGatewayRegistry gateways;
    private final OutboxService outboxService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public PaymentService(PaymentRepository paymentRepository, PaymentGatewayRegistry gateways,
                          OutboxService outboxService, TransactionTemplate transactionTemplate, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.gateways = gateways;
        this.outboxService = outboxService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    /**
     * Idempotent per order: if a payment already exists for the order it is returned unchanged, so
     * a retried checkout cannot create a second charge. The provider call happens outside any
     * database transaction so a slow provider does not hold a connection.
     */
    public PaymentDto createPayment(CreatePaymentRequestDto request, Long userId) {
        PaymentGateway gateway = gateways.active();
        Payment payment;
        try {
            payment = transactionTemplate.execute(tx -> paymentRepository.findByOrderId(request.orderId())
                    .orElseGet(() -> {
                        Payment p = new Payment();
                        p.setOrderId(request.orderId());
                        p.setUserId(userId);
                        p.setAmount(request.amount());
                        p.setCurrency(request.currency());
                        p.setGateway(gateway.name());
                        return paymentRepository.saveAndFlush(p);
                    }));
        } catch (DataIntegrityViolationException e) {
            // Two concurrent requests for the same order: the other one won.
            payment = paymentRepository.findByOrderId(request.orderId()).orElseThrow();
        }
        if (payment.getPaymentLink() != null || payment.getStatus().isFinal()) {
            return PaymentDto.from(payment);
        }

        PaymentGateway.GatewayLink link;
        try {
            link = gateway.createLink(payment, request.customerEmail(), request.customerName());
        } catch (GatewayException e) {
            Long id = payment.getId();
            transactionTemplate.executeWithoutResult(tx -> paymentRepository.findById(id).ifPresent(p -> {
                p.setStatus(PaymentStatus.FAILED);
                p.setFailureReason("Could not create payment link");
            }));
            throw e;
        }
        Long id = payment.getId();
        return transactionTemplate.execute(tx -> {
            Payment p = paymentRepository.findById(id).orElseThrow();
            p.setGatewayReference(link.reference());
            p.setPaymentLink(link.url());
            return PaymentDto.from(p);
        });
    }

    /** Verifies and applies a provider webhook. Unknown event types are acknowledged and ignored. */
    public void handleWebhook(String gatewayName, Map<String, String> headers, String body) {
        PaymentGateway gateway = gateways.byName(gatewayName);
        PaymentGateway.WebhookOutcome outcome = gateway.parseWebhook(headers, body);
        if (outcome == null) {
            return;
        }
        applyOutcome(gateway.name(), outcome.reference(), outcome.status(), outcome.reason());
    }

    /**
     * Providers retry webhooks, so this must be idempotent: once a payment is SUCCEEDED or FAILED,
     * later notifications are ignored. The status change and its Kafka event share one transaction.
     */
    @Transactional
    public PaymentDto applyOutcome(String gatewayName, String reference, PaymentStatus status, String reason) {
        Payment payment = paymentRepository.findByGatewayAndGatewayReference(gatewayName, reference)
                .orElseThrow(() -> new PaymentNotFoundException(gatewayName + "/" + reference));
        if (payment.getStatus().isFinal()) {
            log.info("Ignoring {} for payment {} already {}", status, payment.getId(), payment.getStatus());
            return PaymentDto.from(payment);
        }
        payment.setStatus(status);
        payment.setFailureReason(status == PaymentStatus.FAILED ? reason : null);
        String type = status == PaymentStatus.SUCCEEDED ? PaymentEvent.PAYMENT_SUCCEEDED : PaymentEvent.PAYMENT_FAILED;
        outboxService.enqueue(PaymentEvent.TOPIC, String.valueOf(payment.getOrderId()),
                PaymentEvent.of(type, payment, clock.instant()));
        log.info("Payment {} for order {} is now {}", payment.getId(), payment.getOrderId(), status);
        return PaymentDto.from(payment);
    }

    @Transactional(readOnly = true)
    public PaymentDto getPayment(Long paymentId, Long userId, boolean admin) {
        return PaymentDto.from(visible(paymentRepository.findById(paymentId), String.valueOf(paymentId), userId, admin));
    }

    @Transactional(readOnly = true)
    public PaymentDto getPaymentForOrder(Long orderId, Long userId, boolean admin) {
        return PaymentDto.from(visible(paymentRepository.findByOrderId(orderId), "order " + orderId, userId, admin));
    }

    private Payment visible(java.util.Optional<Payment> payment, String what, Long userId, boolean admin) {
        return payment.filter(p -> admin || p.getUserId().equals(userId))
                .orElseThrow(() -> new PaymentNotFoundException(what));
    }
}
