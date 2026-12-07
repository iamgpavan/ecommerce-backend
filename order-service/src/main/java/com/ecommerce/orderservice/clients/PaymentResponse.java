package com.ecommerce.orderservice.clients;

public record PaymentResponse(String paymentId, String paymentLink, String status) {
}
