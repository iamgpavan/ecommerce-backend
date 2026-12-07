package com.ecommerce.orderservice.clients;

import java.math.BigDecimal;

public record CreatePaymentRequest(Long orderId, BigDecimal amount, String currency, String customerEmail,
                                   String customerName) {
}
