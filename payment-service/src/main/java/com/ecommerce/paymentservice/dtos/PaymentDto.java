package com.ecommerce.paymentservice.dtos;

import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;

import java.math.BigDecimal;

public record PaymentDto(String paymentId, Long orderId, BigDecimal amount, String currency, PaymentStatus status,
                         String gateway, String paymentLink, String failureReason) {
    public static PaymentDto from(Payment p) {
        return new PaymentDto(String.valueOf(p.getId()), p.getOrderId(), p.getAmount(), p.getCurrency(),
                p.getStatus(), p.getGateway(), p.getStatus() == PaymentStatus.CREATED ? p.getPaymentLink() : null,
                p.getFailureReason());
    }
}
