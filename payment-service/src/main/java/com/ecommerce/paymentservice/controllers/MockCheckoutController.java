package com.ecommerce.paymentservice.controllers;

import com.ecommerce.paymentservice.dtos.PaymentDto;
import com.ecommerce.paymentservice.gateways.MockPaymentGateway;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.ecommerce.paymentservice.services.PaymentService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

/** Hosted checkout page for the mock gateway. Only active when payment.gateway=mock. */
@RestController
@RequestMapping("/payments/mock")
@ConditionalOnProperty(name = "payment.gateway", havingValue = MockPaymentGateway.NAME)
public class MockCheckoutController {

    private final PaymentService paymentService;

    public MockCheckoutController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping(value = "/{reference}", produces = MediaType.TEXT_HTML_VALUE)
    public String checkoutPage(@PathVariable("reference") String reference) {
        String ref = HtmlUtils.htmlEscape(reference);
        return """
                <!DOCTYPE html>
                <html><head><title>Mock payment</title></head>
                <body style="font-family:sans-serif;max-width:420px;margin:60px auto">
                  <h2>Mock payment gateway</h2>
                  <p>Reference: <code>%s</code></p>
                  <form method="post" action="%s?outcome=success"><button>Pay successfully</button></form>
                  <br>
                  <form method="post" action="%s?outcome=failure"><button>Simulate failure</button></form>
                </body></html>
                """.formatted(ref, ref, ref);
    }

    @PostMapping("/{reference}")
    public PaymentDto complete(@PathVariable("reference") String reference,
                               @RequestParam(defaultValue = "success") String outcome) {
        boolean success = "success".equalsIgnoreCase(outcome);
        return paymentService.applyOutcome(MockPaymentGateway.NAME, reference,
                success ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED,
                success ? null : "Declined by mock gateway");
    }
}
