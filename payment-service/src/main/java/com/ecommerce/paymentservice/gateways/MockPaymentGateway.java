package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.config.PaymentProperties;
import com.ecommerce.paymentservice.exceptions.InvalidWebhookException;
import com.ecommerce.paymentservice.models.Payment;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Local stand-in for a real provider. The "hosted page" is served by MockCheckoutController and
 * lets you choose success or failure, which exercises the same code path as a real webhook.
 */
@Component
public class MockPaymentGateway implements PaymentGateway {

    public static final String NAME = "mock";

    private final PaymentProperties properties;

    public MockPaymentGateway(PaymentProperties properties) {
        this.properties = properties;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public GatewayLink createLink(Payment payment, String customerEmail, String customerName) {
        String reference = "mock_" + UUID.randomUUID().toString().replace("-", "");
        return new GatewayLink(reference, properties.publicBaseUrl() + "/api/payments/mock/" + reference);
    }

    @Override
    public WebhookOutcome parseWebhook(Map<String, String> headers, String body) {
        throw new InvalidWebhookException("The mock gateway does not send webhooks");
    }
}
