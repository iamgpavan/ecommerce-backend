package com.ecommerce.orderservice.services;

import com.ecommerce.orderservice.clients.PaymentClient;
import com.ecommerce.orderservice.clients.PaymentResponse;
import com.ecommerce.orderservice.clients.ProductClient;
import com.ecommerce.orderservice.clients.ProductDto;
import com.ecommerce.orderservice.dtos.AddressDto;
import com.ecommerce.orderservice.dtos.OrderDto;
import com.ecommerce.orderservice.exceptions.EmptyCartException;
import com.ecommerce.orderservice.exceptions.OutOfStockException;
import com.ecommerce.orderservice.exceptions.ServiceUnavailableException;
import com.ecommerce.orderservice.models.Order;
import com.ecommerce.orderservice.models.OrderStatus;
import com.ecommerce.orderservice.models.OutboxEvent;
import com.ecommerce.orderservice.repositories.CartRepository;
import com.ecommerce.orderservice.repositories.OrderRepository;
import com.ecommerce.orderservice.repositories.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
class OrderServiceIntegrationTest {

    private static final Long USER_ID = 7L;
    private static final OrderService.Customer CUSTOMER =
            new OrderService.Customer(USER_ID, "asha@example.com", "Asha", "token");
    private static final AddressDto ADDRESS =
            new AddressDto("Asha", "12 MG Road", null, "Bengaluru", "Karnataka", "560001", "9876543210");

    @Autowired
    private OrderService orderService;
    @Autowired
    private CartService cartService;
    @Autowired
    private OutboxPublisher outboxPublisher;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CartRepository cartRepository;
    @Autowired
    private OutboxEventRepository outboxRepository;

    @MockBean
    private ProductClient productClient;
    @MockBean
    private PaymentClient paymentClient;
    @MockBean
    private KafkaTemplate<String, String> kafkaTemplate;

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        orderRepository.deleteAll();
        cartRepository.deleteAll();
        when(productClient.getProduct(1L)).thenReturn(new ProductDto(1L, "Clean Code", new BigDecimal("599.00"), 10));
        when(productClient.getProduct(2L)).thenReturn(new ProductDto(2L, "Yoga Mat", new BigDecimal("899.00"), 10));
        cartService.addItem(USER_ID, 1L, 2);
        cartService.addItem(USER_ID, 2L, 1);
    }

    @Test
    void checkoutCreatesPendingOrderAndClearsCart() {
        when(paymentClient.createPayment(any(), eq("token")))
                .thenReturn(new PaymentResponse("pay_1", "https://pay.example/1", "CREATED"));

        OrderDto order = orderService.checkout(CUSTOMER, ADDRESS);

        assertThat(order.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(order.totalAmount()).isEqualByComparingTo("2097.00"); // 2 x 599 + 899
        assertThat(order.paymentLink()).isEqualTo("https://pay.example/1");
        assertThat(cartService.getCart(USER_ID).items()).isEmpty();
        assertThat(eventTypes()).containsExactly("ORDER_PLACED");
    }

    @Test
    void outOfStockCreatesNoOrderAndKeepsCart() {
        doThrow(new OutOfStockException()).when(productClient).reserveStock(any(), anyString());

        assertThatThrownBy(() -> orderService.checkout(CUSTOMER, ADDRESS)).isInstanceOf(OutOfStockException.class);

        assertThat(orderRepository.count()).isZero();
        assertThat(cartService.getCart(USER_ID).items()).hasSize(2);
        verify(paymentClient, never()).createPayment(any(), anyString());
    }

    @Test
    void paymentServiceDownCancelsOrderToReleaseStock() {
        when(paymentClient.createPayment(any(), anyString()))
                .thenThrow(new ServiceUnavailableException("payment-service", null));

        assertThatThrownBy(() -> orderService.checkout(CUSTOMER, ADDRESS))
                .isInstanceOf(ServiceUnavailableException.class);

        Order order = orderRepository.findAll().getFirst();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(eventTypes()).containsExactly("ORDER_PLACED", "ORDER_CANCELLED");
    }

    @Test
    void emptyCartCannotCheckout() {
        cartService.clear(USER_ID);
        assertThatThrownBy(() -> orderService.checkout(CUSTOMER, ADDRESS)).isInstanceOf(EmptyCartException.class);
    }

    @Test
    void paymentSuccessIsIdempotent() {
        Long orderId = placeOrder();

        orderService.markPaid(orderId, "pay_1");
        orderService.markPaid(orderId, "pay_1"); // duplicate delivery

        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(eventTypes()).containsExactly("ORDER_PLACED", "ORDER_CONFIRMED");
    }

    @Test
    void paymentFailureCancelsOrder() {
        Long orderId = placeOrder();

        orderService.markPaymentFailed(orderId, "Card declined");

        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(eventTypes()).containsExactly("ORDER_PLACED", "ORDER_CANCELLED");
    }

    @Test
    void unpaidOrdersExpire() {
        Long orderId = placeOrder();

        int expired = orderService.expireUnpaid(Instant.now().plusSeconds(1));

        assertThat(expired).isEqualTo(1);
        assertThat(orderRepository.findById(orderId).orElseThrow().getStatus()).isEqualTo(OrderStatus.CANCELLED);
    }

    @Test
    void outboxPublisherSendsAndMarksEvents() {
        placeOrder();
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture((SendResult<String, String>) null));

        outboxPublisher.publishPending();

        verify(kafkaTemplate).send(eq("order-events"), anyString(), anyString());
        assertThat(outboxRepository.findAll()).allMatch(e -> e.getPublishedAt() != null);
    }

    @Test
    void outboxKeepsEventWhenKafkaFails() {
        placeOrder();
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));

        outboxPublisher.publishPending();

        OutboxEvent event = outboxRepository.findAll().getFirst();
        assertThat(event.getPublishedAt()).isNull();
        assertThat(event.getAttempts()).isEqualTo(1);
    }

    private Long placeOrder() {
        when(paymentClient.createPayment(any(), anyString()))
                .thenReturn(new PaymentResponse("pay_1", "https://pay.example/1", "CREATED"));
        return orderService.checkout(CUSTOMER, ADDRESS).id();
    }

    private List<String> eventTypes() {
        return outboxRepository.findAll().stream()
                .sorted(java.util.Comparator.comparing(OutboxEvent::getCreatedAt))
                .map(e -> e.getPayload().replaceAll(".*\"type\":\"([A-Z_]+)\".*", "$1"))
                .toList();
    }
}
