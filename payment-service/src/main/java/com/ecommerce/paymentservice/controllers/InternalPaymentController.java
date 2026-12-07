package com.ecommerce.paymentservice.controllers;

import com.ecommerce.paymentservice.dtos.CreatePaymentRequestDto;
import com.ecommerce.paymentservice.dtos.PaymentDto;
import com.ecommerce.paymentservice.services.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Called by order-service during checkout. Not routed by the API gateway, so customers cannot
 * create payments with an amount of their choosing.
 */
@RestController
@RequestMapping("/internal/payments")
public class InternalPaymentController {

    private final PaymentService paymentService;

    public InternalPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreatePaymentRequestDto request) {
        return paymentService.createPayment(request, Long.valueOf(jwt.getSubject()));
    }
}
