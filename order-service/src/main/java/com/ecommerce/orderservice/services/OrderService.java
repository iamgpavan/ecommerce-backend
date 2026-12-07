package com.ecommerce.orderservice.services;

import com.ecommerce.orderservice.clients.CreatePaymentRequest;
import com.ecommerce.orderservice.clients.PaymentClient;
import com.ecommerce.orderservice.clients.PaymentResponse;
import com.ecommerce.orderservice.clients.ProductClient;
import com.ecommerce.orderservice.clients.ProductDto;
import com.ecommerce.orderservice.clients.StockRequest;
import com.ecommerce.orderservice.dtos.AddressDto;
import com.ecommerce.orderservice.dtos.OrderDto;
import com.ecommerce.orderservice.dtos.PageResponse;
import com.ecommerce.orderservice.events.OrderEvent;
import com.ecommerce.orderservice.exceptions.EmptyCartException;
import com.ecommerce.orderservice.exceptions.InvalidOrderStateException;
import com.ecommerce.orderservice.exceptions.OrderNotFoundException;
import com.ecommerce.orderservice.exceptions.ServiceUnavailableException;
import com.ecommerce.orderservice.models.Cart;
import com.ecommerce.orderservice.models.Order;
import com.ecommerce.orderservice.models.OrderItem;
import com.ecommerce.orderservice.models.OrderStatus;
import com.ecommerce.orderservice.repositories.CartRepository;
import com.ecommerce.orderservice.repositories.OrderRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Checkout is a saga across three services:
 * <ol>
 *   <li>reserve stock in product-service (synchronous, all-or-nothing);</li>
 *   <li>save the order as PENDING_PAYMENT together with an ORDER_PLACED outbox event;</li>
 *   <li>ask payment-service for a payment link.</li>
 * </ol>
 * If a later step fails, the order is cancelled and an ORDER_CANCELLED event makes product-service
 * put the stock back (compensation). The payment result arrives later as a Kafka event.
 */
@Slf4j
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final ProductClient productClient;
    private final PaymentClient paymentClient;
    private final OutboxService outboxService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, CartRepository cartRepository,
                        ProductClient productClient, PaymentClient paymentClient, OutboxService outboxService,
                        TransactionTemplate transactionTemplate, Clock clock) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.productClient = productClient;
        this.paymentClient = paymentClient;
        this.outboxService = outboxService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    public record Customer(Long userId, String email, String name, String bearerToken) {
    }

    public OrderDto checkout(Customer customer, AddressDto address) {
        record Line(Long productId, int quantity) {
        }
        List<Line> lines = transactionTemplate.execute(tx -> cartRepository.findByUserId(customer.userId())
                .map(Cart::getItems)
                .orElse(List.of())
                .stream().map(i -> new Line(i.getProductId(), i.getQuantity())).toList());
        if (lines == null || lines.isEmpty()) {
            throw new EmptyCartException();
        }

        // 1. Current prices, then reserve stock. Nothing is written locally until stock is secured.
        Order order = new Order();
        order.setUserId(customer.userId());
        order.setUserEmail(customer.email());
        order.setShippingAddress(address.toEntity());
        for (Line line : lines) {
            ProductDto product = productClient.getProduct(line.productId());
            OrderItem item = new OrderItem();
            item.setProductId(product.id());
            item.setProductTitle(product.title());
            item.setUnitPrice(product.price());
            item.setQuantity(line.quantity());
            order.addItem(item);
        }
        order.setTotalAmount(order.getItems().stream().map(OrderItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        StockRequest stock = new StockRequest(lines.stream()
                .map(l -> new StockRequest.Item(l.productId(), l.quantity())).toList());
        productClient.reserveStock(stock, customer.bearerToken());

        // 2. Persist the order and its event atomically; empty the cart.
        Order saved;
        try {
            saved = transactionTemplate.execute(tx -> {
                Order o = orderRepository.save(order);
                outboxService.enqueue(OrderEvent.TOPIC, String.valueOf(o.getId()),
                        OrderEvent.of(OrderEvent.ORDER_PLACED, o, null, clock.instant()));
                cartRepository.findByUserId(customer.userId()).ifPresent(c -> c.getItems().clear());
                return o;
            });
        } catch (RuntimeException e) {
            log.error("Saving order failed after stock was reserved; releasing stock", e);
            productClient.releaseStock(stock, customer.bearerToken());
            throw e;
        }

        // 3. Payment link. On failure, cancel the order so the stock is released.
        PaymentResponse payment;
        try {
            payment = paymentClient.createPayment(new CreatePaymentRequest(saved.getId(), saved.getTotalAmount(),
                    saved.getCurrency(), customer.email(), customer.name()), customer.bearerToken());
        } catch (ServiceUnavailableException e) {
            log.warn("Payment creation failed for order {}; cancelling", saved.getId());
            transactionTemplate.executeWithoutResult(tx -> cancel(saved.getId(), "Payment could not be started"));
            throw e;
        }
        return transactionTemplate.execute(tx -> {
            Order o = orderRepository.findWithItemsById(saved.getId()).orElseThrow();
            o.setPaymentId(payment.paymentId());
            o.setPaymentLink(payment.paymentLink());
            return OrderDto.from(o);
        });
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderDto> getOrders(Long userId, Pageable pageable) {
        return PageResponse.from(orderRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable).map(OrderDto::from));
    }

    @Transactional(readOnly = true)
    public OrderDto getOrder(Long orderId, Long userId, boolean admin) {
        return OrderDto.from(findVisible(orderId, userId, admin));
    }

    @Transactional
    public OrderDto cancelByCustomer(Long orderId, Long userId, boolean admin) {
        findVisible(orderId, userId, admin);
        return OrderDto.from(cancel(orderId, "Cancelled by customer"));
    }

    /** Idempotent: a repeated PAYMENT_SUCCEEDED for an already-paid order changes nothing. */
    @Transactional
    public void markPaid(Long orderId, String paymentId) {
        Order order = orderRepository.findWithItemsById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.getStatus() == OrderStatus.PAID) {
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            // Paid after the order was cancelled/expired: needs a refund, flagged for operations.
            log.error("Payment {} received for order {} in status {}; refund required",
                    paymentId, orderId, order.getStatus());
            return;
        }
        order.setStatus(OrderStatus.PAID);
        order.setPaymentId(paymentId);
        outboxService.enqueue(OrderEvent.TOPIC, String.valueOf(orderId),
                OrderEvent.of(OrderEvent.ORDER_CONFIRMED, order, null, clock.instant()));
    }

    @Transactional
    public void markPaymentFailed(Long orderId, String reason) {
        Order order = orderRepository.findWithItemsById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            return;
        }
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        outboxService.enqueue(OrderEvent.TOPIC, String.valueOf(orderId),
                OrderEvent.of(OrderEvent.ORDER_CANCELLED, order, reason == null ? "Payment failed" : reason,
                        clock.instant()));
    }

    /** Cancels orders left unpaid past the payment window so their stock goes back on sale. */
    @Transactional
    public int expireUnpaid(Instant cutoff) {
        List<Order> stale = orderRepository.findTop100ByStatusAndCreatedAtBefore(OrderStatus.PENDING_PAYMENT, cutoff);
        stale.forEach(o -> cancel(o.getId(), "Payment window expired"));
        return stale.size();
    }

    private Order cancel(Long orderId, String reason) {
        Order order = orderRepository.findWithItemsById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new InvalidOrderStateException(orderId, order.getStatus());
        }
        order.setStatus(OrderStatus.CANCELLED);
        outboxService.enqueue(OrderEvent.TOPIC, String.valueOf(orderId),
                OrderEvent.of(OrderEvent.ORDER_CANCELLED, order, reason, clock.instant()));
        return order;
    }

    private Order findVisible(Long orderId, Long userId, boolean admin) {
        Order order = orderRepository.findWithItemsById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
        if (!admin && !order.getUserId().equals(userId)) {
            throw new OrderNotFoundException(orderId); // do not reveal other users' order ids
        }
        return order;
    }
}
