package com.ecommerce.orderservice.dtos;

import com.ecommerce.orderservice.models.Order;
import com.ecommerce.orderservice.models.OrderItem;
import com.ecommerce.orderservice.models.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderDto(Long id, OrderStatus status, BigDecimal totalAmount, String currency,
                       List<Item> items, AddressDto shippingAddress, String paymentLink, Instant createdAt) {

    public record Item(Long productId, String title, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
        static Item from(OrderItem i) {
            return new Item(i.getProductId(), i.getProductTitle(), i.getUnitPrice(), i.getQuantity(), i.lineTotal());
        }
    }

    public static OrderDto from(Order o) {
        return new OrderDto(o.getId(), o.getStatus(), o.getTotalAmount(), o.getCurrency(),
                o.getItems().stream().map(Item::from).toList(), AddressDto.from(o.getShippingAddress()),
                o.getStatus() == OrderStatus.PENDING_PAYMENT ? o.getPaymentLink() : null, o.getCreatedAt());
    }
}
