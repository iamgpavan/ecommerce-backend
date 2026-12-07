package com.ecommerce.paymentservice.controllers;

import com.ecommerce.paymentservice.services.PaymentService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Provider callbacks. The body is taken as the raw string because signatures are computed over
 * the exact bytes the provider sent; re-serialising parsed JSON would break verification.
 */
@RestController
@RequestMapping("/payments/webhook")
public class WebhookController {

    private final PaymentService paymentService;

    public WebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/{gateway}")
    public Map<String, String> receive(@PathVariable("gateway") String gateway, @RequestHeader HttpHeaders headers,
                                       @RequestBody String body) {
        Map<String, String> lowerCased = new HashMap<>();
        headers.forEach((name, values) -> lowerCased.put(name.toLowerCase(), values.isEmpty() ? null : values.getFirst()));
        paymentService.handleWebhook(gateway, lowerCased, body);
        return Map.of("status", "received");
    }
}
