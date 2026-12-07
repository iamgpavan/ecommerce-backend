package com.ecommerce.paymentservice.controllers;

import com.ecommerce.paymentservice.dtos.PaymentDto;
import com.ecommerce.paymentservice.services.PaymentService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/{id}")
    public PaymentDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable("id") Long id) {
        return paymentService.getPayment(id, Long.valueOf(jwt.getSubject()), isAdmin(jwt));
    }

    @GetMapping("/order/{orderId}")
    public PaymentDto getForOrder(@AuthenticationPrincipal Jwt jwt, @PathVariable("orderId") Long orderId) {
        return paymentService.getPaymentForOrder(orderId, Long.valueOf(jwt.getSubject()), isAdmin(jwt));
    }

    private static boolean isAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMIN");
    }
}
