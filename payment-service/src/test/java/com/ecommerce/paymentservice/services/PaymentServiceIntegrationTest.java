package com.ecommerce.paymentservice.services;

import com.ecommerce.paymentservice.dtos.CreatePaymentRequestDto;
import com.ecommerce.paymentservice.dtos.PaymentDto;
import com.ecommerce.paymentservice.exceptions.PaymentNotFoundException;
import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.ecommerce.paymentservice.repositories.OutboxEventRepository;
import com.ecommerce.paymentservice.repositories.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class PaymentServiceIntegrationTest {

    @Autowired
    private PaymentService paymentService;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private OutboxEventRepository outboxRepository;
    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        paymentRepository.deleteAll();
    }

    @Test
    void createIsIdempotentPerOrder() {
        PaymentDto first = paymentService.createPayment(request(42L), 7L);
        PaymentDto second = paymentService.createPayment(request(42L), 7L);

        assertThat(first.paymentId()).isEqualTo(second.paymentId());
        assertThat(first.paymentLink()).startsWith("http://localhost:8080/api/payments/mock/mock_");
        assertThat(paymentRepository.count()).isEqualTo(1);
    }

    @Test
    void successfulOutcomeIsAppliedOnceAndPublished() {
        paymentService.createPayment(request(43L), 7L);
        Payment payment = paymentRepository.findByOrderId(43L).orElseThrow();

        paymentService.applyOutcome("mock", payment.getGatewayReference(), PaymentStatus.SUCCEEDED, null);
        // provider retries, and a late failure notification must not undo the success
        paymentService.applyOutcome("mock", payment.getGatewayReference(), PaymentStatus.SUCCEEDED, null);
        paymentService.applyOutcome("mock", payment.getGatewayReference(), PaymentStatus.FAILED, "late");

        assertThat(paymentRepository.findByOrderId(43L).orElseThrow().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(outboxRepository.findAll()).hasSize(1)
                .first().satisfies(e -> {
                    assertThat(e.getTopic()).isEqualTo("payment-events");
                    assertThat(e.getPayload()).contains("\"type\":\"PAYMENT_SUCCEEDED\"", "\"orderId\":43");
                });
    }

    @Test
    void failedOutcomeCarriesReason() {
        paymentService.createPayment(request(44L), 7L);
        String reference = paymentRepository.findByOrderId(44L).orElseThrow().getGatewayReference();

        PaymentDto dto = paymentService.applyOutcome("mock", reference, PaymentStatus.FAILED, "Card declined");

        assertThat(dto.status()).isEqualTo(PaymentStatus.FAILED);
        assertThat(outboxRepository.findAll().getFirst().getPayload()).contains("Card declined");
    }

    @Test
    void usersCannotSeeOthersPayments() {
        Long id = Long.valueOf(paymentService.createPayment(request(45L), 7L).paymentId());

        assertThat(paymentService.getPayment(id, 7L, false).orderId()).isEqualTo(45L);
        assertThatThrownBy(() -> paymentService.getPayment(id, 8L, false))
                .isInstanceOf(PaymentNotFoundException.class);
        assertThat(paymentService.getPayment(id, 8L, true).orderId()).isEqualTo(45L);
    }

    private static CreatePaymentRequestDto request(Long orderId) {
        return new CreatePaymentRequestDto(orderId, new BigDecimal("2097.00"), "INR", "asha@example.com", "Asha");
    }
}
